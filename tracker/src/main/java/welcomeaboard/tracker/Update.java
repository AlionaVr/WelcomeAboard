package welcomeaboard.tracker;

import static welcomeaboard.tracker.Frappe.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

/**
 * tracker/update.sh: applies status, Assign To and comments to tasks as the owner's user.
 *
 * <p>Input: a JSON list with one change per task, for example
 * {@code [{"id": "T13", "status": ["Working", "Pending Review"], "assign": true, "comment": "Plan change: ..."}]}.
 * Each status is saved on its own, so the history shows the path; "Completed" needs "completed_on" (YYYY-MM-DD) and
 * records the owner as Completed By. A task already on the path continues from its current status, and a rerun skips
 * what is already done. The whole file is checked before the first write; each save then commits on its own, so after
 * a failure part-way a rerun finishes the rest.
 */
final class Update {

    static final List<String> STATUSES = List.of("Open", "Working", "Pending Review", "Completed", "Cancelled"); // PLAN 8
    private static final Set<String> KEYS = Set.of("id", "status", "assign", "comment", "completed_on");

    record Change(String id, List<String> status, boolean assign, String comment, String completedOn) {
    }

    private Update() {
    }

    static void run(Frappe frappe, String owner, Path changesFile) {
        List<Change> changes = parse(read(changesFile));
        Tracker.checkOwner(frappe, owner);
        String project = Tracker.findProject(frappe);
        if (project == null) {
            throw new TrackerException("no project " + Tracker.PROJECT + "; run tracker/load.sh first");
        }
        Map<String, String> tasks = Tracker.tasks(frappe, project);
        Set<String> unknown = new TreeSet<>();
        changes.forEach(change -> {
            if (!tasks.containsKey(change.id())) {
                unknown.add(change.id());
            }
        });
        if (!unknown.isEmpty()) {
            throw new TrackerException("no task with ID " + unknown);
        }
        for (Change change : changes) {
            System.out.println(apply(frappe, owner, tasks.get(change.id()), change));
        }
    }

    private static JsonNode read(Path file) {
        try {
            return Frappe.JSON.readTree(file.toFile());
        } catch (IOException e) {
            throw new TrackerException(file + ": " + e.getMessage());
        }
    }

    /** Checks every change before anything is written. */
    static List<Change> parse(JsonNode json) {
        if (json == null || !json.isArray()) {
            throw new TrackerException("changes must be a JSON list of objects");
        }
        List<Change> changes = new ArrayList<>();
        for (JsonNode item : json) {
            if (!item.isObject() || !item.path("id").isTextual()) {
                throw new TrackerException("each change needs an \"id\": " + item);
            }
            String id = item.get("id").asText();
            Set<String> unknownKeys = new TreeSet<>();
            item.fieldNames().forEachRemaining(key -> {
                if (!KEYS.contains(key)) {
                    unknownKeys.add(key);
                }
            });
            if (!unknownKeys.isEmpty()) {
                throw new TrackerException(id + ": unknown keys " + unknownKeys);
            }
            List<String> status = new ArrayList<>();
            JsonNode path = item.path("status");
            if (!path.isMissingNode() && !path.isArray()) {
                throw new TrackerException(id + ": status must be a list, for example [\"Working\"]");
            }
            path.forEach(node -> status.add(node.asText()));
            Set<String> unknownStatus = new TreeSet<>(status);
            unknownStatus.removeAll(STATUSES);
            if (!unknownStatus.isEmpty()) {
                throw new TrackerException(id + ": unknown status " + unknownStatus);
            }
            JsonNode assign = item.path("assign");
            if (!assign.isMissingNode() && !assign.isBoolean()) {
                throw new TrackerException(id + ": assign must be true or false");
            }
            JsonNode comment = item.path("comment");
            if (!comment.isMissingNode() && !(comment.isTextual() && !comment.asText().isBlank())) {
                throw new TrackerException(id + ": comment must be text");
            }
            String completedOn = item.path("completed_on").isMissingNode() ? null : item.get("completed_on").asText();
            if (status.contains("Completed") && completedOn == null) {
                throw new TrackerException(id + ": Completed needs completed_on");
            }
            if (completedOn != null) {
                try {
                    LocalDate.parse(completedOn);
                } catch (DateTimeParseException e) {
                    throw new TrackerException(id + ": completed_on must be YYYY-MM-DD, not " + completedOn);
                }
            }
            changes.add(new Change(id, List.copyOf(status), assign.asBoolean(false),
                    comment.isMissingNode() ? null : comment.asText(), completedOn));
        }
        return changes;
    }

    /** The statuses still to save: after the current one if the task is on the path, else the whole path. */
    static List<String> remaining(List<String> path, String current) {
        int at = path.indexOf(current);
        return at < 0 ? path : path.subList(at + 1, path.size());
    }

    private static String apply(Frappe frappe, String owner, String name, Change change) {
        List<String> done = new ArrayList<>();

        if (change.assign() && !assignees(state(frappe, name)).contains(owner)) {
            ObjectNode args = Frappe.JSON.createObjectNode().put("doctype", "Task").put("name", name);
            args.putArray("assign_to").add(owner);
            frappe.method("frappe.desk.form.assign_to.add", args);
            done.add("assigned");
        }

        // Read after assigning: the lock below needs the current "modified".
        JsonNode task = state(frappe, name);
        String modified = task.path("modified").asText();
        for (String status : remaining(change.status(), task.path("status").asText())) {
            ObjectNode fields = Frappe.JSON.createObjectNode().put("status", status).put("modified", modified);
            if (status.equals("Completed")) {
                fields.put("completed_on", change.completedOn());
                // ERPNext never fills completed_by; its "On Task Completion" energy point rule reads it.
                fields.put("completed_by", owner);
            }
            modified = frappe.update("Task", name, fields).path("modified").asText();
            done.add(status);
        }

        String text = change.comment();
        if (text != null && !frappe.exists("Comment", List.of(filter("reference_doctype", "=", "Task"),
                filter("reference_name", "=", name), filter("comment_type", "=", "Comment"),
                filter("content", "=", text)))) {
            // The desk's own comment call; it takes author and email from the session, the arguments are required.
            ObjectNode args = Frappe.JSON.createObjectNode().put("reference_doctype", "Task")
                    .put("reference_name", name).put("content", text).put("comment_email", owner)
                    .put("comment_by", owner);
            frappe.method("frappe.desk.form.utils.add_comment", args);
            done.add("comment");
        }

        return change.id() + ": " + (done.isEmpty() ? "no change" : String.join(", ", done));
    }

    private static JsonNode state(Frappe frappe, String name) {
        return frappe.list("Task", List.of(filter("name", "=", name)), List.of("status", "modified", "_assign"), null)
                .get(0);
    }

    /** _assign holds a JSON list of logins as text. */
    static List<String> assignees(JsonNode task) {
        String assign = task.path("_assign").asText("");
        if (assign.isBlank()) {
            return List.of();
        }
        try {
            List<String> users = new ArrayList<>();
            Frappe.JSON.readTree(assign).forEach(user -> users.add(user.asText()));
            return users;
        } catch (IOException e) {
            throw new TrackerException("cannot read _assign: " + e.getMessage());
        }
    }
}
