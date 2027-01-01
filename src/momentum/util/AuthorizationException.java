package momentum.util;

/**
 * Thrown when the signed-in account is not allowed to do what was asked. The operation has
 * then not happened: the check always runs before anything is read or changed.
 */
public class AuthorizationException extends RuntimeException {

    private static final long serialVersionUID = 1L;

    public AuthorizationException(String message) {
        super(message);
    }
}
