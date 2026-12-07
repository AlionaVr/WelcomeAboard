package welcomeaboard.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.fasterxml.jackson.databind.JsonNode;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LoadTest {

    static final Map<String, String> TASKS = Map.of("P1", "TASK-1", "T04", "TASK-4", "T05", "TASK-5", "T07", "TASK-7");
    static final PlanRow ROW = new PlanRow("T07", "P1", "Tracker setup", "R", "D", List.of("T04", "T05"), "S", "");

    @Test
    void taskInLineWithThePlanNeedsNoSave() throws Exception {
        JsonNode task = Frappe.JSON.readTree("""
                {"subject": "T07 Tracker setup", "expected_time": 2.0, "parent_task": "TASK-1",
                 "description": "<p><strong>Result:</strong> R</p><p><strong>Done when:</strong> D</p>",
                 "depends_on": [{"name": "a", "task": "TASK-4"}, {"name": "b", "task": "TASK-5"}]}""");
        List<String> done = new ArrayList<>();
        assertEquals("{}", Load.sync(task, ROW, TASKS, done, new ArrayList<>()).toString());
        assertEquals(List.of(), done);
    }

    @Test
    void sendsOnlyWhatDiffersAndKeepsExistingRows() throws Exception {
        JsonNode task = Frappe.JSON.readTree("""
                {"subject": "T07 Old", "expected_time": 4, "parent_task": null, "description": "<p>free text</p>",
                 "depends_on": [{"name": "a", "task": "TASK-4", "idx": 1}]}""");
        List<String> done = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        JsonNode fields = Load.sync(task, ROW, TASKS, done, warnings);
        assertEquals(List.of("subject", "expected time", "parent P1", "depends on T05"), done);
        assertEquals(List.of("T07: no Result or Done when paragraph in the description; update it by hand"), warnings);
        assertEquals(Frappe.JSON.readTree("""
                {"subject": "T07 Tracker setup", "expected_time": 2, "parent_task": "TASK-1",
                 "depends_on": [{"name": "a", "task": "TASK-4", "idx": 1}, {"task": "TASK-5"}]}"""), fields);
    }

    @Test
    void phaseHasNoParent() throws Exception {
        PlanRow phase = new PlanRow("P1", "", "Infrastructure", "", "", List.of(), "", "");
        JsonNode task = Frappe.JSON.readTree("""
                {"subject": "P1 Infrastructure", "expected_time": 0, "parent_task": "TASK-9",
                 "description": "<p>Phase of the plan: its work items are the child tasks of this group.</p>",
                 "depends_on": []}""");
        List<String> done = new ArrayList<>();
        assertEquals("{\"parent_task\":null}", Load.sync(task, phase, TASKS, done, new ArrayList<>()).toString());
        assertEquals(List.of("parent none"), done);
    }
}
