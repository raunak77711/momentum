package momentum.controller;

import momentum.model.User;

/**
 * Who is signed in at the moment. There is one Session per running application. Only
 * {@link AuthController} starts one (after checking a password) and ends it on log out:
 * {@code begin} and {@code end} are not visible outside this package, so no screen can
 * sign somebody in.
 */
public final class Session {

    // volatile: the password check runs on a background thread, the screens on the EDT
    private volatile User user;

    void begin(User signedIn) {
        user = signedIn;
    }

    void end() {
        user = null;
    }

    /** The signed-in account, or null. */
    public User getUser() {
        return user;
    }

    public boolean isSignedIn() {
        return user != null;
    }
}
