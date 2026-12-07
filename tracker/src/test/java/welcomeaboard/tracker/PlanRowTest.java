package welcomeaboard.tracker;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class PlanRowTest {

    static final String HEADER = "id,phase,subject,result,done_when,depends_on,size,notes\n";

    @TempDir
    Path dir;

    @Test
    void parsesQuotedFields() {
        assertEquals(List.of(List.of("a", "b, \"c\"", "line\nbreak", ""), List.of("x")),
                PlanRow.parseCsv("a,\"b, \"\"c\"\"\",\"line\nbreak\",\r\nx"));
    }

    @Test
    void readsRowsAndSplitsDependencies() throws IOException {
        Path csv = write(HEADER + "P1,,Infra,,,,,\nT02,P1,Server,R,D,\"T03, T04\",S,\nT03,P1,DNS,R,D,,S,\nT04,P1,X,R,D,,M,\n");
        List<PlanRow> rows = PlanRow.read(csv);
        assertEquals(4, rows.size());
        assertTrue(rows.get(0).isPhase());
        assertEquals(List.of("T03", "T04"), rows.get(1).dependsOn());
    }

    @Test
    void rejectsUnknownAndDuplicateIds() throws IOException {
        assertThrows(TrackerException.class, () -> PlanRow.read(write(HEADER + "T02,P9,Server,R,D,,S,\n")));
        assertThrows(TrackerException.class,
                () -> PlanRow.read(write(HEADER + "P1,,Infra,,,,,\nP1,,Again,,,,,\n")));
        assertThrows(TrackerException.class, () -> PlanRow.read(write("id,subject\nP1,Infra\n")));
    }

    private Path write(String text) throws IOException {
        return Files.writeString(dir.resolve("tasks.csv"), text);
    }
}
