package momentum.util;

import java.io.IOException;

/**
 * A CSV file could not be parsed (for example a quoted field is never closed).
 * It is an IOException because it is a problem with reading a file.
 */
public class CsvFormatException extends IOException {

    private static final long serialVersionUID = 1L;

    private final int lineNumber;

    public CsvFormatException(String message, int lineNumber) {
        super(message + " (line " + lineNumber + ")");
        this.lineNumber = lineNumber;
    }

    public int getLineNumber() {
        return lineNumber;
    }
}
