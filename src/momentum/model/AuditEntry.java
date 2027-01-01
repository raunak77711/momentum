package momentum.model;

import java.time.LocalDateTime;
import java.util.Locale;

/**
 * One line of the audit log: who did what to which account or record, and how it ended.
 * Only identifiers are kept. Passwords, hashes, names, titles and descriptions never are.
 *
 * @param timestamp     when it happened
 * @param administrator username of the administrator ("unknown" if it matches no account)
 * @param action        what was done
 * @param target        identifier of the account or record, e.g. "account:sam" or "activity:sam/12"
 * @param outcome       how it ended
 */
public record AuditEntry(LocalDateTime timestamp, String administrator, Action action, String target,
                         Outcome outcome) {

    /** The administrative operations that are logged. */
    public enum Action {
        ADMIN_SET_UP("Administrator set up"),
        SIGN_IN("Signed in"),
        SIGN_OUT("Signed out"),
        ACCESS_REFUSED("Access refused"),
        ACCOUNT_ACTIVATED("Account activated"),
        ACCOUNT_DEACTIVATED("Account deactivated"),
        ACCOUNT_DELETED("Account deleted"),
        RECORD_CREATED("Record created"),
        RECORD_UPDATED("Record updated"),
        RECORD_DELETED("Record deleted"),
        CHANGE_UNDONE("Record change undone"),
        CATEGORY_CREATED("Category created"),
        CATEGORY_RENAMED("Category renamed"),
        CATEGORY_DELETED("Category deleted"),
        BACKUP_CREATED("Backup created");

        private final String label;

        Action(String label) {
            this.label = label;
        }

        public static Action fromText(String text) {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** How an operation ended. */
    public enum Outcome {
        /** Done and saved. */
        SUCCESS("Success"),
        /** Refused by a rule: wrong password, no permission, last administrator. */
        DENIED("Denied"),
        /** Allowed, but a file could not be written; the change was reversed. */
        FAILED("Failed");

        private final String label;

        Outcome(String label) {
            this.label = label;
        }

        public static Outcome fromText(String text) {
            return valueOf(text.trim().toUpperCase(Locale.ROOT));
        }

        @Override
        public String toString() {
            return label;
        }
    }

    // ---- identifiers, written the same way everywhere

    public static String account(String username) {
        return "account:" + username;
    }

    public static String activity(String owner, int activityId) {
        return "activity:" + owner + "/" + activityId;
    }

    public static String category(String owner, int categoryId) {
        return "category:" + owner + "/" + categoryId;
    }
}
