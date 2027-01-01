package momentum.controller;

import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.User;
import momentum.util.AccessPolicy;
import momentum.util.AuthorizationException;

/**
 * Decides what the signed-in account may do. It is asked in two places:
 * <ul>
 *   <li>the administrator controllers call {@link #requireAdmin()} before every operation;</li>
 *   <li>FileHandler calls it as its {@link AccessPolicy} before touching a user's files.</li>
 * </ul>
 * Hiding a button is therefore never the only protection. The answer comes from the account
 * list, not from the copy made at sign-in, so a deactivated account loses its rights at once.
 */
public class AuthorizationService implements AccessPolicy {

    private final Session session;
    private final AccountRegistry accounts;
    private final AuditLog auditLog;

    AuthorizationService(Session session, AccountRegistry accounts, AuditLog auditLog) {
        this.session = session;
        this.accounts = accounts;
        this.auditLog = auditLog;
    }

    /** The signed-in account as it is stored now, or null if nobody with an active account is signed in. */
    private User currentUser() {
        User signedIn = session.getUser();
        User stored = signedIn == null ? null : accounts.findLoaded(signedIn.getUsername());
        return stored != null && stored.getId() == signedIn.getId() && stored.isActive() ? stored : null;
    }

    public boolean isAdmin() {
        User user = currentUser();
        return user != null && user.isAdmin();
    }

    /**
     * Returns the signed-in administrator.
     *
     * @throws AuthorizationException if nobody, or an ordinary user, is signed in
     */
    public User requireAdmin() {
        User user = currentUser();
        if (user == null) {
            throw new AuthorizationException("Sign in as an administrator to do this.");
        }
        if (!user.isAdmin()) {
            auditLog.record(user.getUsername(), Action.ACCESS_REFUSED, AuditEntry.account(user.getUsername()),
                    Outcome.DENIED);
            throw new AuthorizationException("Only an administrator can do this.");
        }
        return user;
    }

    /** Ordinary users may use their own records only; administrators may use every account's. */
    @Override
    public void checkUserData(String username) {
        User user = currentUser();
        if (user == null) {
            throw new AuthorizationException("Sign in to open these records.");
        }
        if (!user.isAdmin() && !user.getUsername().equals(username)) {
            throw new AuthorizationException("These records belong to another account.");
        }
    }

    @Override
    public void checkAdministration() {
        requireAdmin();
    }
}
