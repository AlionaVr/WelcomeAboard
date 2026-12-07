package welcomeaboard.tracker;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;

/** One row of docs/tasks.csv, written by tracker/PlanToCsv.java from the task table in docs/PLAN.md section 8. */
record PlanRow(String id, String phase, String subject, String result, String doneWhen, List<String> dependsOn,
        String size, String notes) {

    static final List<String> HEADER =
            List.of("id", "phase", "subject", "result", "done_when", "depends_on", "size", "notes");

    boolean isPhase() {
        return phase.isEmpty();
    }

    /** Rows in file order; fails on no rows, a duplicate ID or a phase or dependency that is not a row. */
    static List<PlanRow> read(Path csv) {
        String text;
        try {
            text = Files.readString(csv, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new TrackerException("cannot read " + csv + ": " + e.getMessage());
        }
        List<List<String>> records = parseCsv(text);
        if (records.isEmpty() || !records.get(0).equals(HEADER)) {
            throw new TrackerException(csv + ": the header is not " + String.join(",", HEADER));
        }
        List<PlanRow> rows = new ArrayList<>();
        for (List<String> record : records.subList(1, records.size())) {
            if (record.size() != HEADER.size()) {
                throw new TrackerException(csv + ": a row has " + record.size() + " fields: " + record);
            }
            List<String> dependsOn = Arrays.stream(record.get(5).split(","))
                    .map(String::strip).filter(item -> !item.isEmpty()).toList();
            rows.add(new PlanRow(record.get(0), record.get(1), record.get(2), record.get(3), record.get(4), dependsOn,
                    record.get(6), record.get(7)));
        }
        Set<String> ids = new HashSet<>();
        Set<String> links = new TreeSet<>();
        for (PlanRow row : rows) {
            ids.add(row.id());
            if (!row.isPhase()) {
                links.add(row.phase());
            }
            links.addAll(row.dependsOn());
        }
        links.removeAll(ids);
        if (rows.isEmpty() || ids.size() != rows.size() || !links.isEmpty()) {
            throw new TrackerException(csv + ": no rows, duplicate IDs or unknown IDs " + links
                    + "; regenerate it with tracker/PlanToCsv.java");
        }
        return rows;
    }

    /** RFC 4180 records: quoted fields may hold commas, doubled quotes and line breaks; a final line break is optional. */
    static List<List<String>> parseCsv(String text) {
        List<List<String>> records = new ArrayList<>();
        List<String> record = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean quoted = false;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (quoted) {
                if (c != '"') {
                    field.append(c);
                } else if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                    field.append('"');
                    i++;
                } else {
                    quoted = false;
                }
            } else if (c == '"') {
                quoted = true;
            } else if (c == ',') {
                record.add(field.toString());
                field.setLength(0);
            } else if (c == '\n' || c == '\r') {
                if (c == '\r' && i + 1 < text.length() && text.charAt(i + 1) == '\n') {
                    i++;
                }
                record.add(field.toString());
                field.setLength(0);
                records.add(record);
                record = new ArrayList<>();
            } else {
                field.append(c);
            }
        }
        if (quoted) {
            throw new TrackerException("CSV ends inside a quoted field");
        }
        if (field.length() > 0 || !record.isEmpty()) {
            record.add(field.toString());
            records.add(record);
        }
        return records;
    }
}
