package welcomeaboard.tracker;

import static welcomeaboard.tracker.Frappe.filter;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.node.ArrayNode;
import com.fasterxml.jackson.databind.node.ObjectNode;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

/**
 * tracker/load.sh: loads docs/tasks.csv into the tracker, project "Welcome Aboard" with its phases and tasks.
 *
 * <p>Idempotent: it creates what is missing and finds tasks by the plan ID at the start of their subject. The plan
 * owns a task's subject, its Result and Done when paragraphs, its expected time, its parent and its Depends On rows
 * (added, never removed), and a rerun brings them in line with the CSV. People own the rest: status, the Notes
 * paragraph, comments and dates are never touched, and nothing is deleted. Everything is written as the owner's
 * user, so the history shows the owner (PLAN section 8). Each save commits on its own; after a failure part-way a
 * rerun finishes the rest.
 */
final class Load {

    static final String PLAN_URL = "https://github.com/AlionaVr/WelcomeAboard/blob/main/docs/PLAN.md";
    // First commit of the plan repository and the submission deadline (PLAN Decision log Q3).
    static final String START_DATE = "2026-12-03";
    static final String END_DATE = "2026-12-08";
    static final String READER_ROLE = "Tracker Reader";
    // Reviewer account that reads the tracker; the owner sets its password by hand. .example never receives mail.
    static final String REVIEWER = "tracker-reviewer@welcome-aboard.example";
    // PLAN section 8 estimate: S = 2 h, M = 4 h, L = 8 h.
    static final Map<String, Integer> HOURS = Map.of("S", 2, "M", 4, "L", 8);

    static final String PROJECT_NOTES = """
            <p>Tracker for Welcome Aboard: an access request filed in ERPNext is approved with one button in Telegram.</p>
            <p>The plan is <a href="%s">docs/PLAN.md</a>; codes such as (2.4), E5 or Q7 point to its sections, edge
            cases and decisions. Phases P0 to P8 group the tasks in the order of work, and Depends On lists what comes first.
            Each task says what it delivers (Result), how it is checked (Done when) and what we learned (Notes).</p>
            <p>Statuses: Open, Working, Pending Review (works, not re-checked yet), Completed. Dropped work is Cancelled with
            a reason. Plan changes are comments that start with "Plan change:".</p>
            """.formatted(PLAN_URL);

    private final Frappe frappe;
    private final List<String> changes = new ArrayList<>();
    private final List<String> warnings = new ArrayList<>();

    private Load(Frappe frappe) {
        this.frappe = frappe;
    }

    static void run(Frappe frappe, String owner, Path csv) {
        List<PlanRow> rows = PlanRow.read(csv);
        Tracker.checkOwner(frappe, owner);
        Load load = new Load(frappe);
        load.enableTaskHistory();
        load.setupReader();
        load.loadTasks(load.ensureProject(), rows);

        load.changes.forEach(System.out::println);
        load.warnings.forEach(warning -> System.out.println("WARNING: " + warning));
        System.out.printf("%d plan rows, %d changes, %d warnings%n", rows.size(), load.changes.size(),
                load.warnings.size());
    }

    /** Task does not track changes by default, so status moves would be missing from its timeline. */
    private void enableTaskHistory() {
        JsonNode meta = frappe.methodGet("frappe.desk.form.load.getdoctype", Map.of("doctype", "Task")).path("docs")
                .path(0);
        if (meta.path("track_changes").asInt() == 1) {
            return;
        }
        // What the desk's Customize Form saves; Property Setter clears the Task cache on validate.
        frappe.insert("Property Setter", Frappe.JSON.createObjectNode().put("doctype_or_field", "DocType")
                .put("doc_type", "Task").put("property", "track_changes").put("value", "1")
                .put("property_type", "Check").put("is_system_generated", 0));
        changes.add("Task: track changes on");
    }

    /**
     * A role that reads the tracker and a reviewer account that holds only this role. No write rights; like any
     * reader in Frappe it can still comment, like and assign, and the timeline shows it.
     */
    private void setupReader() {
        if (!frappe.exists("Role", List.of(filter("name", "=", READER_ROLE)))) {
            frappe.insert("Role", Frappe.JSON.createObjectNode().put("role_name", READER_ROLE).put("desk_access", 1));
            changes.add("role " + READER_ROLE + " created");
        }

        for (String doctype : List.of("Project", "Task")) {
            if (!frappe.exists("Custom DocPerm", List.of(filter("parent", "=", doctype),
                    filter("role", "=", READER_ROLE), filter("permlevel", "=", 0)))) {
                // Role Permissions Manager's own calls: the standard rules are copied, then this one is added.
                String manager = "frappe.core.page.permission_manager.permission_manager.";
                frappe.method(manager + "add", Frappe.JSON.createObjectNode().put("parent", doctype)
                        .put("role", READER_ROLE).put("permlevel", 0));
                frappe.method(manager + "update", Frappe.JSON.createObjectNode().put("doctype", doctype)
                        .put("role", READER_ROLE).put("permlevel", 0).put("ptype", "report").put("value", "1"));
                changes.add(doctype + ": read and report for " + READER_ROLE);
            }
        }

        if (!frappe.exists("User", List.of(filter("name", "=", REVIEWER)))) {
            ObjectNode user = Frappe.JSON.createObjectNode().put("email", REVIEWER).put("first_name", "Tracker")
                    .put("last_name", "Reviewer").put("send_welcome_email", 0).put("default_workspace", "Projects");
            user.putArray("roles").addObject().put("role", READER_ROLE);
            // Frappe lists a module's workspace when any report in it is readable; block all but Projects.
            ArrayNode blocked = user.putArray("block_modules");
            frappe.list("Module Def", List.of(filter("name", "!=", "Projects")), List.of("name"), "name asc")
                    .forEach(module -> blocked.addObject().put("module", module.path("name").asText()));
            frappe.insert("User", user);
            changes.add("user " + REVIEWER + " created without a password");
        } else {
            JsonNode user = frappe.get("User", REVIEWER);
            ArrayNode roles = rows(user, "roles");
            boolean hasRole = false;
            for (JsonNode role : roles) {
                hasRole |= READER_ROLE.equals(role.path("role").asText());
            }
            if (!hasRole) {
                ObjectNode fields = Frappe.JSON.createObjectNode().put("modified", user.path("modified").asText());
                fields.putArray("roles").addAll(roles).addObject().put("role", READER_ROLE);
                frappe.update("User", REVIEWER, fields);
                changes.add("user " + REVIEWER + ": role " + READER_ROLE + " added");
            }
        }
    }

    private String ensureProject() {
        String name = Tracker.findProject(frappe);
        if (name != null) {
            return name;
        }
        String company = frappe.methodGet("frappe.client.get_single_value",
                Map.of("doctype", "Global Defaults", "field", "default_company")).path("message").asText("");
        if (company.isEmpty()) {
            throw new TrackerException("no default company: finish the setup wizard");
        }
        name = frappe.insert("Project", Frappe.JSON.createObjectNode().put("project_name", Tracker.PROJECT)
                .put("company", company).put("expected_start_date", START_DATE).put("expected_end_date", END_DATE)
                .put("percent_complete_method", "Task Completion").put("notes", PROJECT_NOTES))
                .path("name").asText();
        changes.add("project " + Tracker.PROJECT + " created as " + name);
        return name;
    }

    private void loadTasks(String project, List<PlanRow> rows) {
        Map<String, String> tasks = Tracker.tasks(frappe, project);

        // Pass 1: create the missing tasks in plan order, unlinked: a task may depend on one created later.
        for (PlanRow row : rows) {
            if (tasks.containsKey(row.id())) {
                continue;
            }
            String name = frappe.insert("Task", Frappe.JSON.createObjectNode().put("project", project)
                    .put("subject", row.id() + " " + row.subject()).put("is_group", row.isPhase() ? 1 : 0)
                    .put("expected_time", HOURS.getOrDefault(row.size(), 0))
                    .put("description", PlanText.describe(row)))
                    .path("name").asText();
            tasks.put(row.id(), name);
            changes.add(row.id() + ": created as " + name);
        }

        // Pass 2: bring the plan's part of every task in line with its row, now that every ID has a task.
        for (PlanRow row : rows) {
            String name = tasks.get(row.id());
            JsonNode task = frappe.get("Task", name);
            List<String> done = new ArrayList<>();
            ObjectNode fields = sync(task, row, tasks, done, warnings);
            if (!done.isEmpty()) {
                fields.put("modified", task.path("modified").asText());
                frappe.update("Task", name, fields);
                changes.add(row.id() + ": " + String.join(", ", done));
            }
        }
    }

    /**
     * The fields the plan owns that differ from the row, as a PUT body; names what changed in {@code done}.
     * Status and Notes stay as people left them.
     */
    static ObjectNode sync(JsonNode task, PlanRow row, Map<String, String> tasks, List<String> done,
            List<String> warnings) {
        ObjectNode fields = Frappe.JSON.createObjectNode();
        String subject = row.id() + " " + row.subject();
        if (!subject.equals(task.path("subject").asText())) {
            fields.put("subject", subject);
            done.add("subject");
        }
        int hours = HOURS.getOrDefault(row.size(), 0);
        if (task.path("expected_time").asDouble() != hours) {
            fields.put("expected_time", hours);
            done.add("expected time");
        }
        String current = task.path("description").asText("");
        String description = PlanText.planDescription(current, row);
        if (description == null) {
            warnings.add(row.id() + ": no Result or Done when paragraph in the description; update it by hand");
        } else if (!description.equals(current)) {
            fields.put("description", description);
            done.add("description");
        }
        String parent = row.isPhase() ? null : tasks.get(row.phase());
        String currentParent = task.path("parent_task").asText("");
        if (!Objects.equals(currentParent.isEmpty() ? null : currentParent, parent)) {
            fields.put("parent_task", parent);
            done.add("parent " + (row.isPhase() ? "none" : row.phase()));
        }
        ArrayNode dependsOn = rows(task, "depends_on");
        Set<String> linked = new HashSet<>();
        dependsOn.forEach(link -> linked.add(link.path("task").asText()));
        for (String dependency : row.dependsOn()) {
            if (linked.add(tasks.get(dependency))) {
                dependsOn.addObject().put("task", tasks.get(dependency));
                done.add("depends on " + dependency);
            }
        }
        // The rows sent replace the table: existing rows go back as read (by name), new ones are added.
        if (dependsOn.size() != task.path("depends_on").size()) {
            fields.set("depends_on", dependsOn);
        }
        return fields;
    }

    /** A copy of a child table as read; an absent table is empty. */
    private static ArrayNode rows(JsonNode doc, String table) {
        JsonNode rows = doc.path(table);
        return rows.isArray() ? ((ArrayNode) rows).deepCopy() : Frappe.JSON.createArrayNode();
    }
}
