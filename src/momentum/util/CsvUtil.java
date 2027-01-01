package momentum.util;

import java.util.ArrayList;
import java.util.List;

/**
 * Reads and writes CSV text (RFC 4180 style).
 * <p>
 * A field is wrapped in double quotes when it contains a comma, a quote, a line break or
 * leading/trailing spaces; quotes inside it are doubled ("" means one "). This is what lets
 * titles such as {@code Read "Clean Code", ch. 2} and multi-line descriptions be stored
 * safely in one row.
 */
public final class CsvUtil {

    private static final String LINE_END = "\n";

    private CsvUtil() {
    }

    /** Quotes a single field only when needed. */
    public static String escape(String field) {
        String value = field == null ? "" : field;
        boolean needsQuotes = value.contains(",") || value.contains("\"") || value.contains("\n")
                || value.contains("\r") || (!value.isEmpty()
                && (Character.isWhitespace(value.charAt(0)) || Character.isWhitespace(value.charAt(value.length() - 1))));
        if (!needsQuotes) {
            return value;
        }
        return "\"" + value.replace("\"", "\"\"") + "\"";
    }

    /** Joins fields into one CSV row (without the line break). */
    public static String toLine(List<String> fields) {
        StringBuilder line = new StringBuilder();
        for (int i = 0; i < fields.size(); i++) {
            if (i > 0) {
                line.append(',');
            }
            line.append(escape(fields.get(i)));
        }
        return line.toString();
    }

    /** Converts a list of rows into complete CSV text, one row per line. */
    public static String toCsv(List<List<String>> rows) {
        StringBuilder text = new StringBuilder();
        for (List<String> row : rows) {
            text.append(toLine(row)).append(LINE_END);
        }
        return text.toString();
    }

    /**
     * Parses CSV text into rows of fields. Blank lines are skipped.
     *
     * @throws CsvFormatException if a quoted field is never closed or text follows a closing quote
     */
    public static List<List<String>> parse(String content) throws CsvFormatException {
        List<List<String>> rows = new ArrayList<>();
        if (content == null || content.isEmpty()) {
            return rows;
        }
        String text = content.charAt(0) == '\uFEFF' ? content.substring(1) : content; // drop a UTF-8 BOM

        List<String> row = new ArrayList<>();
        StringBuilder field = new StringBuilder();
        boolean inQuotes = false;
        boolean fieldWasQuoted = false;
        boolean rowHasContent = false;
        int line = 1;
        int quoteStartLine = 1;

        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (inQuotes) {
                if (c == '"') {
                    if (i + 1 < text.length() && text.charAt(i + 1) == '"') {
                        field.append('"'); // "" inside quotes is one literal quote
                        i++;
                    } else {
                        inQuotes = false;  // closing quote
                    }
                } else {
                    if (c == '\n') {
                        line++;
                    }
                    field.append(c);       // commas and line breaks are data inside quotes
                }
                continue;
            }
            switch (c) {
                case '"':
                    if (field.length() > 0 || fieldWasQuoted) {
                        throw new CsvFormatException("Unexpected quote inside an unquoted field", line);
                    }
                    inQuotes = true;
                    fieldWasQuoted = true;
                    rowHasContent = true;
                    quoteStartLine = line;
                    break;
                case ',':
                    row.add(field.toString());
                    field.setLength(0);
                    fieldWasQuoted = false;
                    rowHasContent = true;
                    break;
                case '\r':
                    break; // Windows line endings: the following \n ends the row
                case '\n':
                    if (rowHasContent || field.length() > 0) {
                        row.add(field.toString());
                        rows.add(row);
                    }
                    row = new ArrayList<>();
                    field.setLength(0);
                    fieldWasQuoted = false;
                    rowHasContent = false;
                    line++;
                    break;
                default:
                    if (fieldWasQuoted) {
                        throw new CsvFormatException("Text after a closing quote", line);
                    }
                    field.append(c);
                    rowHasContent = true;
            }
        }
        if (inQuotes) {
            throw new CsvFormatException("A quoted field is never closed", quoteStartLine);
        }
        if (rowHasContent || field.length() > 0) {
            row.add(field.toString());
            rows.add(row);
        }
        return rows;
    }
}
