import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Turns the task table of docs/PLAN.md section 8 into docs/tasks.csv for tracker/load.sh.
 * Run from the repository root (JDK 21, no build): java tracker/PlanToCsv.java docs/PLAN.md docs/tasks.csv
 * Fails on anything the loader could not link: duplicate IDs, a task outside a phase, an unknown size or dependency.
 */
public class PlanToCsv {

    static final String SECTION = "## 8. Task breakdown";
    static final List<String> HEADER = List.of("ID", "Task", "Result", "Done when", "Depends on", "Size");
    static final List<String> CSV_HEADER =
            List.of("id", "phase", "subject", "result", "done_when", "depends_on", "size", "notes");
    static final Pattern PHASE_ID = Pattern.compile("\\*\\*(P\\d+)\\*\\*");
    // "**Name**" with an optional "(note)" after it; P8 keeps its parenthesis inside the bold name.
    static final Pattern PHASE_NAME = Pattern.compile("\\*\\*(.+?)\\*\\*(?:\\s*\\((.+)\\))?");
    static final Pattern TASK_ID = Pattern.compile("T\\d{2}");
    // Anything shaped like an ID is a dependency and must name a task; a typo such as "T7" must not become prose.
    static final Pattern ID_LIKE = Pattern.compile("(?i)[PT]\\d+");
    static final Set<String> SIZES = Set.of("S", "M", "L");
    static final String NONE = "—";

    record Row(String id, String phase, String subject, String result, String doneWhen,
               List<String> dependsOn, String size, String notes) {}

    public static void main(String[] args) throws IOException {
        if (args.length != 2) {
            System.err.println("usage: java tracker/PlanToCsv.java docs/PLAN.md docs/tasks.csv");
            System.exit(2);
        }
        try {
            List<Row> rows = parse(Files.readAllLines(Path.of(args[0]), StandardCharsets.UTF_8));
            Files.writeString(Path.of(args[1]), toCsv(rows), StandardCharsets.UTF_8);
            long phases = rows.stream().filter(row -> row.phase().isEmpty()).count();
            System.out.printf("%s: %d phases, %d tasks%n", args[1], phases, rows.size() - phases);
        } catch (IllegalArgumentException e) {
            System.err.println("ERROR: " + e.getMessage());
            System.exit(1);
        }
    }

    static List<Row> parse(List<String> lines) {
        int at = indexOf(lines, 0, line -> line.startsWith(SECTION), "heading '" + SECTION + "'");
        at = indexOf(lines, at, line -> line.startsWith("| ID |"), "task table in section 8");
        if (!cells(lines.get(at), at).equals(HEADER)) {
            throw new IllegalArgumentException("line %d: table header is not %s".formatted(at + 1, HEADER));
        }
        at += 2; // header and |---| separator

        Map<String, Row> rows = new LinkedHashMap<>();
        String phase = null;
        for (; at < lines.size() && lines.get(at).startsWith("|"); at++) {
            List<String> cells = cells(lines.get(at), at);
            Matcher phaseId = PHASE_ID.matcher(cells.get(0));
            Row row;
            if (phaseId.matches()) {
                phase = phaseId.group(1);
                row = phaseRow(phase, cells, at);
            } else if (TASK_ID.matcher(cells.get(0)).matches()) {
                if (phase == null) {
                    throw new IllegalArgumentException("line %d: task before the first phase".formatted(at + 1));
                }
                row = taskRow(phase, cells, at);
            } else {
                throw new IllegalArgumentException("line %d: '%s' is not a phase or task ID".formatted(at + 1, cells.get(0)));
            }
            if (rows.putIfAbsent(row.id(), row) != null) {
                throw new IllegalArgumentException("line %d: duplicate ID %s".formatted(at + 1, row.id()));
            }
        }

        if (rows.isEmpty()) {
            throw new IllegalArgumentException("line %d: task table has no rows".formatted(at + 1));
        }
        for (Row row : rows.values()) {
            for (String dependency : row.dependsOn()) {
                Row target = rows.get(dependency);
                if (target == null || target.phase().isEmpty() || dependency.equals(row.id())) {
                    throw new IllegalArgumentException("%s depends on %s, which is not another task".formatted(row.id(), dependency));
                }
            }
        }
        return List.copyOf(rows.values());
    }

    static Row phaseRow(String id, List<String> cells, int at) {
        Matcher name = PHASE_NAME.matcher(cells.get(1));
        if (!name.matches() || cells.subList(2, 6).stream().anyMatch(cell -> !cell.isEmpty())) {
            throw new IllegalArgumentException("line %d: phase row must be '**Name** (note)' with empty columns".formatted(at + 1));
        }
        String note = name.group(2) == null ? "" : capitalize(name.group(2)) + ".";
        return new Row(id, "", name.group(1), "", "", List.of(), "", note);
    }

    static Row taskRow(String phase, List<String> cells, int at) {
        List<String> dependsOn = new ArrayList<>();
        List<String> waitsFor = new ArrayList<>();
        if (!cells.get(4).equals(NONE)) {
            for (String item : cells.get(4).split(",", -1)) {
                String token = item.strip();
                if (token.isEmpty()) {
                    throw new IllegalArgumentException("line %d: empty item in Depends on".formatted(at + 1));
                }
                (ID_LIKE.matcher(token).matches() ? dependsOn : waitsFor).add(token);
            }
        }
        String size = cells.get(5);
        if (!SIZES.contains(size)) {
            throw new IllegalArgumentException("line %d: size '%s' is not one of %s".formatted(at + 1, size, SIZES));
        }
        if (cells.subList(1, 4).stream().anyMatch(String::isEmpty)) {
            throw new IllegalArgumentException("line %d: Task, Result and Done when must be filled".formatted(at + 1));
        }
        String notes = waitsFor.isEmpty() ? "" : "Also waits for: " + String.join(", ", waitsFor) + ".";
        return new Row(cells.get(0), phase, cells.get(1), cells.get(2), cells.get(3), dependsOn, size, notes);
    }

    static List<String> cells(String line, int at) {
        String inner = line.strip();
        if (!inner.endsWith("|")) {
            throw new IllegalArgumentException("line %d: table row must end with '|'".formatted(at + 1));
        }
        String[] parts = inner.substring(1, inner.length() - 1).split("\\|", -1);
        if (parts.length != HEADER.size()) {
            throw new IllegalArgumentException("line %d: %d columns, expected %d".formatted(at + 1, parts.length, HEADER.size()));
        }
        List<String> cells = new ArrayList<>();
        for (String part : parts) {
            cells.add(part.strip());
        }
        return cells;
    }

    static int indexOf(List<String> lines, int from, java.util.function.Predicate<String> test, String what) {
        for (int i = from; i < lines.size(); i++) {
            if (test.test(lines.get(i))) {
                return i;
            }
        }
        throw new IllegalArgumentException("no " + what);
    }

    static String capitalize(String text) {
        return Character.toUpperCase(text.charAt(0)) + text.substring(1);
    }

    static String toCsv(List<Row> rows) {
        StringBuilder out = new StringBuilder();
        appendLine(out, CSV_HEADER);
        for (Row row : rows) {
            appendLine(out, List.of(row.id(), row.phase(), row.subject(), row.result(), row.doneWhen(),
                    String.join(", ", row.dependsOn()), row.size(), row.notes()));
        }
        return out.toString();
    }

    // RFC 4180: quote a field that holds a comma, quote or line break; double the quotes inside.
    static void appendLine(StringBuilder out, List<String> fields) {
        for (int i = 0; i < fields.size(); i++) {
            String field = fields.get(i);
            if (i > 0) {
                out.append(',');
            }
            if (field.matches("(?s).*[,\"\r\n].*")) {
                out.append('"').append(field.replace("\"", "\"\"")).append('"');
            } else {
                out.append(field);
            }
        }
        out.append('\n');
    }
}
