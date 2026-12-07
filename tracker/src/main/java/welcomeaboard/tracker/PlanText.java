package welcomeaboard.tracker;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Task descriptions in the PLAN section 8 template: Result, Done when, Notes paragraphs. The plan owns Result and
 * Done when of a work item and the whole description of a phase; Notes and anything else people wrote stay.
 */
final class PlanText {

    private static final Pattern CODE = Pattern.compile("`([^`]+)`");
    private static final Pattern TAG = Pattern.compile("<[^>]+>");
    private static final Pattern ENTITY = Pattern.compile("&(#[0-9]+|#[xX][0-9a-fA-F]+|[a-zA-Z]+);");

    private PlanText() {
    }

    /** A new task's description. A phase has one plan paragraph. */
    static String describe(PlanRow row) {
        if (row.isPhase()) {
            String notes = row.notes().isEmpty() ? "" : " " + inline(row.notes());
            return "<p>Phase of the plan: its work items are the child tasks of this group." + notes + "</p>";
        }
        return paragraph("Result", row.result()) + paragraph("Done when", row.doneWhen())
                + paragraph("Notes", row.notes().isEmpty() ? "—" : row.notes());
    }

    /**
     * The current description with the plan's paragraphs taken from the row, or null if one of them is missing.
     * Paragraphs are compared as text, because the desk editor rewrites the HTML.
     */
    static String planDescription(String current, PlanRow row) {
        if (current == null || current.isEmpty()) {
            return describe(row);
        }
        if (row.isPhase()) {
            return textOf(current).equals(textOf(describe(row))) ? current : describe(row);
        }
        for (String[] part : new String[][] {{"Result", row.result()}, {"Done when", row.doneWhen()}}) {
            String wanted = paragraph(part[0], part[1]);
            Matcher found = Pattern.compile("<p[^>]*>\\s*<strong>" + Pattern.quote(part[0]) + ":</strong>.*?</p>",
                    Pattern.DOTALL | Pattern.UNICODE_CHARACTER_CLASS).matcher(current);
            if (!found.find()) {
                return null;
            }
            if (!textOf(found.group()).equals(textOf(wanted))) {
                current = current.substring(0, found.start()) + wanted + current.substring(found.end());
            }
        }
        return current;
    }

    static String paragraph(String label, String text) {
        return "<p><strong>" + label + ":</strong> " + inline(text) + "</p>";
    }

    /** Plan text as HTML; inline `code` stays code. */
    static String inline(String text) {
        String escaped = text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
        return CODE.matcher(escaped).replaceAll(m -> Matcher.quoteReplacement("<code>" + m.group(1) + "</code>"));
    }

    /** Visible text of an HTML fragment, whitespace collapsed (the editor adds &nbsp; and wrappers). */
    static String textOf(String fragment) {
        String text = unescape(TAG.matcher(fragment).replaceAll(""));
        StringBuilder out = new StringBuilder();
        boolean space = false;
        for (int i = 0; i < text.length(); ) {
            int c = text.codePointAt(i);
            i += Character.charCount(c);
            // Python's str.split() treats no-break spaces as whitespace too; Character.isWhitespace does not.
            if (Character.isWhitespace(c) || Character.isSpaceChar(c)) {
                space = !out.isEmpty();
            } else {
                if (space) {
                    out.append(' ');
                    space = false;
                }
                out.appendCodePoint(c);
            }
        }
        return out.toString();
    }

    /** Numeric references and the named ones that the plan text and the desk editor produce; others stay as written. */
    static String unescape(String text) {
        return ENTITY.matcher(text).replaceAll(m -> {
            String name = m.group(1);
            String value = switch (name) {
                case "amp" -> "&";
                case "lt" -> "<";
                case "gt" -> ">";
                case "quot" -> "\"";
                case "apos" -> "'";
                case "nbsp" -> " ";
                default -> name.startsWith("#") ? codePoint(name) : null;
            };
            return Matcher.quoteReplacement(value != null ? value : m.group());
        });
    }

    private static String codePoint(String reference) {
        try {
            int code = reference.startsWith("#x") || reference.startsWith("#X")
                    ? Integer.parseInt(reference.substring(2), 16)
                    : Integer.parseInt(reference.substring(1));
            return Character.isValidCodePoint(code) ? Character.toString(code) : null;
        } catch (NumberFormatException e) {
            return null;
        }
    }
}
