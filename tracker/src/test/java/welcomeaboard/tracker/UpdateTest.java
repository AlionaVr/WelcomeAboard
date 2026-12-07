package welcomeaboard.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.List;
import org.junit.jupiter.api.Test;

class UpdateTest {

    static List<Update.Change> parse(String json) throws Exception {
        return Update.parse(Frappe.JSON.readTree(json));
    }

    static String error(String json) {
        return assertThrows(TrackerException.class, () -> parse(json)).getMessage();
    }

    @Test
    void parsesAChange() throws Exception {
        assertEquals(List.of(new Update.Change("T13", List.of("Working", "Completed"), true, "Done.", "2026-12-07"),
                        new Update.Change("T14", List.of(), false, null, null)),
                parse("[{\"id\": \"T13\", \"status\": [\"Working\", \"Completed\"], \"assign\": true,"
                        + " \"comment\": \"Done.\", \"completed_on\": \"2026-12-07\"}, {\"id\": \"T14\"}]"));
    }

    @Test
    void refusesBadInputBeforeAnyWrite() {
        assertEquals("changes must be a JSON list of objects", error("{\"id\": \"T13\"}"));
        assertEquals("T13: unknown keys [notes]", error("[{\"id\": \"T13\", \"notes\": \"x\"}]"));
        assertEquals("T13: unknown status [Done]", error("[{\"id\": \"T13\", \"status\": [\"Done\"]}]"));
        assertEquals("T13: status must be a list, for example [\"Working\"]",
                error("[{\"id\": \"T13\", \"status\": \"Working\"}]"));
        assertEquals("T13: Completed needs completed_on", error("[{\"id\": \"T13\", \"status\": [\"Completed\"]}]"));
        assertEquals("T13: completed_on must be YYYY-MM-DD, not 7.12.2026", error(
                "[{\"id\": \"T13\", \"status\": [\"Completed\"], \"completed_on\": \"7.12.2026\"}]"));
        assertEquals("T13: assign must be true or false", error("[{\"id\": \"T13\", \"assign\": \"yes\"}]"));
        assertEquals("T13: comment must be text", error("[{\"id\": \"T13\", \"comment\": \" \"}]"));
    }

    @Test
    void resumesAfterTheCurrentStatus() {
        List<String> path = List.of("Working", "Pending Review", "Completed");
        assertEquals(path, Update.remaining(path, "Open"));
        assertEquals(List.of("Completed"), Update.remaining(path, "Pending Review"));
        assertEquals(List.of(), Update.remaining(path, "Completed"));
    }

    @Test
    void readsAssignees() throws Exception {
        JsonNode task = Frappe.JSON.readTree("{\"_assign\": \"[\\\"owner@example.com\\\"]\"}");
        assertEquals(List.of("owner@example.com"), Update.assignees(task));
        assertEquals(List.of(), Update.assignees(Frappe.JSON.readTree("{\"_assign\": null}")));
    }
}
