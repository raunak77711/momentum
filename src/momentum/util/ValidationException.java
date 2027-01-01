package momentum.util;

/**
 * Thrown when user input breaks a rule. It extends IllegalArgumentException (an invalid
 * argument was supplied) and also remembers which form field was wrong, so the view can
 * highlight that field and show the message right under it.
 */
public class ValidationException extends IllegalArgumentException {

    private static final long serialVersionUID = 1L;

    private final String field;

    public ValidationException(String field, String message) {
        super(message);
        this.field = field;
    }

    /** Name of the invalid field, e.g. "title" or "duration" (see {@link Validator} constants). */
    public String getField() {
        return field;
    }
}
