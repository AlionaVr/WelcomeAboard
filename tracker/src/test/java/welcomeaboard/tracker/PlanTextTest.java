package welcomeaboard.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.util.List;
import org.junit.jupiter.api.Test;

class PlanTextTest {

    static PlanRow item(String result, String doneWhen, String notes) {
        return new PlanRow("T07", "P1", "Tracker setup", result, doneWhen, List.of("T04"), "S", notes);
    }

    @Test
    void inlineEscapesHtmlAndKeepsCode() {
        assertEquals("a &lt;b&gt; &amp; <code>x &lt; y</code>", PlanText.inline("a <b> & `x < y`"));
    }

    @Test
    void describesItemAndPhase() {
        assertEquals("<p><strong>Result:</strong> R</p><p><strong>Done when:</strong> D</p>"
                + "<p><strong>Notes:</strong> —</p>", PlanText.describe(item("R", "D", "")));
        assertEquals("<p>Phase of the plan: its work items are the child tasks of this group. <code>n</code></p>",
                PlanText.describe(new PlanRow("P1", "", "Infrastructure", "", "", List.of(), "", "`n`")));
    }

    @Test
    void emptyDescriptionGetsTheTemplate() {
        assertEquals(PlanText.describe(item("R", "D", "N")), PlanText.planDescription("", item("R", "D", "N")));
    }

    @Test
    void editorRewrittenHtmlWithTheSameTextStays() {
        String edited = "<div class=\"ql-editor\"><p><strong>Result:</strong>&nbsp;tasks in&nbsp;<code>ERPNext</code></p>"
                + "<p> <strong>Done when:</strong> rerun &amp; 0 changes</p><p><strong>Notes:</strong> mine</p></div>";
        assertEquals(edited, PlanText.planDescription(edited, item("tasks in `ERPNext`", "rerun & 0 changes", "")));
    }

    @Test
    void changedPlanParagraphIsReplacedAndNotesStay() {
        String current = "<p><strong>Result:</strong> old</p><p><strong>Done when:</strong> D</p>"
                + "<p><strong>Notes:</strong> learned &lt;this&gt;</p>";
        assertEquals("<p><strong>Result:</strong> new</p><p><strong>Done when:</strong> D</p>"
                + "<p><strong>Notes:</strong> learned &lt;this&gt;</p>", PlanText.planDescription(current, item("new", "D", "")));
    }

    @Test
    void missingPlanParagraphIsReported() {
        assertNull(PlanText.planDescription("<p><strong>Result:</strong> R</p><p>free text</p>", item("R", "D", "")));
    }

    @Test
    void phaseDescriptionBelongsToThePlan() {
        PlanRow phase = new PlanRow("P1", "", "Infrastructure", "", "", List.of(), "", "");
        assertEquals(PlanText.describe(phase), PlanText.planDescription("<p>someone's text</p>", phase));
        String same = "<p>Phase of the plan:&nbsp;its work items are the child tasks of this group.</p>";
        assertEquals(same, PlanText.planDescription(same, phase));
    }

    @Test
    void textOfCollapsesWhitespaceAndDecodesEntities() {
        assertEquals("a b \"c\" é → &unknown;",
                PlanText.textOf(" <p>a&nbsp; <b>b</b></p>\n&quot;c&quot; &#233; &#x2192; &unknown; "));
    }
}
