package momentum.model;

import java.time.LocalDateTime;

/**
 * A local account. The plain-text password is never stored: only a random salt
 * and the PBKDF2 hash of (password + salt), both Base64 encoded.
 * <p>
 * Objects of this class never change. {@link #withActive(boolean)} and {@link #withId(int)}
 * return a changed copy; there is deliberately no way to change the {@link Role}.
 */
public class User {

    private final int id;
    private final String username;
    private final String displayName;
    private final String salt;
    private final String passwordHash;
    private final int iterations;
    private final LocalDateTime createdAt;
    private final Role role;
    private final boolean active;

    public User(int id, String username, String displayName, String salt, String passwordHash,
                int iterations, LocalDateTime createdAt, Role role, boolean active) {
        this.id = id;
        this.username = username;
        this.displayName = displayName;
        this.salt = salt;
        this.passwordHash = passwordHash;
        this.iterations = iterations;
        this.createdAt = createdAt;
        this.role = role;
        this.active = active;
    }

    /**
     * An active ordinary account that has no number yet. Accounts saved before roles existed
     * are read with this constructor, which is what makes them ordinary users.
     */
    public User(String username, String displayName, String salt, String passwordHash,
                int iterations, LocalDateTime createdAt) {
        this(0, username, displayName, salt, passwordHash, iterations, createdAt, Role.USER, true);
    }

    /** The same account with another number (given once, when the account is saved first). */
    public User withId(int newId) {
        return new User(newId, username, displayName, salt, passwordHash, iterations, createdAt, role, active);
    }

    /** The same account, activated or deactivated. */
    public User withActive(boolean nowActive) {
        return new User(id, username, displayName, salt, passwordHash, iterations, createdAt, role, nowActive);
    }

    /** Account number, unique on this computer and never given to another account. */
    public int getId() {
        return id;
    }

    /** Lower-case, unique login name; also used as the name of the user's data folder. */
    public String getUsername() {
        return username;
    }

    public String getDisplayName() {
        return displayName;
    }

    /** First word of the display name, used in the welcome message. */
    public String getFirstName() {
        String trimmed = displayName.trim();
        int space = trimmed.indexOf(' ');
        return space < 0 ? trimmed : trimmed.substring(0, space);
    }

    public String getSalt() {
        return salt;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public int getIterations() {
        return iterations;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public Role getRole() {
        return role;
    }

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    /** False when an administrator has deactivated the account; it can then not sign in. */
    public boolean isActive() {
        return active;
    }
}
