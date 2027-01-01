package momentum.model;

import java.util.Locale;

/**
 * What an account is allowed to do. The role is set once, when the account is created, and
 * no method in Momentum changes it afterwards, so an ordinary account can never be promoted.
 */
public enum Role {
    /** Uses the personal workspace and sees only their own records. */
    USER("User"),
    /** Uses the Admin Console and manages the accounts and records on this computer. */
    ADMIN("Administrator");

    private final String label;

    Role(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** Reads the value stored in users.csv; throws IllegalArgumentException for anything else. */
    public static Role fromText(String text) {
        return valueOf(text.trim().toUpperCase(Locale.ROOT));
    }

    @Override
    public String toString() {
        return label;
    }
}
