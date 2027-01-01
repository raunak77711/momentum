package momentum.util;

/**
 * Asked by {@link FileHandler} before it touches private files. This is the second line of
 * defence: the controllers check permissions as well, but even a controller that forgot to
 * would be stopped here. The rules themselves are in AuthorizationService.
 */
public interface AccessPolicy {

    /** Throws {@link AuthorizationException} unless this account's records may be read and saved. */
    void checkUserData(String username);

    /** Throws {@link AuthorizationException} unless an administrator is signed in. */
    void checkAdministration();
}
