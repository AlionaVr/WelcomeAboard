package welcomeaboard.tracker;

import static welcomeaboard.tracker.Frappe.filter;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;

/** The tracker in ERPNext Projects: project "Welcome Aboard", its tasks found by the plan ID that starts each subject. */
final class Tracker {

    static final String PROJECT = "Welcome Aboard";
    private static final Pattern PLAN_ID = Pattern.compile("[PT]\\d+");

    private Tracker() {
    }

    /** The token must belong to TRACKER_OWNER, the owner's own login: never Administrator, never a service user. */
    static void checkOwner(Frappe frappe, String owner) {
        if (owner == null || owner.isBlank() || owner.equals("Administrator")) {
            throw new TrackerException("TRACKER_OWNER must be your ERPNext login, not Administrator");
        }
        String user = frappe.loggedUser();
        if (!owner.equals(user)) {
            throw new TrackerException("TRACKER_API_TOKEN belongs to " + user + ", not to TRACKER_OWNER " + owner);
        }
    }

    /** The project's name (PROJ-....), or null when it does not exist yet. */
    static String findProject(Frappe frappe) {
        List<JsonNode> projects =
                frappe.list("Project", List.of(filter("project_name", "=", PROJECT)), List.of("name"), null);
        if (projects.size() > 1) {
            throw new TrackerException(projects.size() + " projects named " + PROJECT + ": " + projects);
        }
        return projects.isEmpty() ? null : projects.get(0).path("name").asText();
    }

    /** Plan ID -> Task name, from the first word of each subject in the project. */
    static Map<String, String> tasks(Frappe frappe, String project) {
        Map<String, String> tasks = new LinkedHashMap<>();
        for (JsonNode task : frappe.list("Task", List.of(filter("project", "=", project)), List.of("name", "subject"),
                "name asc")) {
            String planId = task.path("subject").asText().split(" ", 2)[0];
            if (!PLAN_ID.matcher(planId).matches()) {
                continue;
            }
            String name = task.path("name").asText();
            String other = tasks.putIfAbsent(planId, name);
            if (other != null) {
                throw new TrackerException("two tasks with ID " + planId + ": " + other + " and " + name);
            }
        }
        return tasks;
    }
}
