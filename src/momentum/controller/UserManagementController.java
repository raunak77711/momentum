package momentum.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;

import momentum.model.AccountSummary;
import momentum.model.Activity;
import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.FileHandler;
import momentum.util.SortUtil;
import momentum.util.ValidationException;
import momentum.util.Validator;

/**
 * The accounts as an administrator sees them: list, search, sort, activate, deactivate and
 * delete. Only ordinary accounts can be changed, and views only ever receive an
 * {@link AccountSummary}, which contains no password data.
 */
public class UserManagementController {

    /** The orders offered for the account table. */
    public enum AccountSort {
        CREATED("Date registered", Comparator.comparing(AccountSummary::createdAt).thenComparingInt(AccountSummary::id)),
        USERNAME("Username", Comparator.comparing(AccountSummary::username)),
        ROLE("Role", Comparator.comparing(AccountSummary::role)),
        STATUS("Status", Comparator.comparing(AccountSummary::active)),
        ACTIVITIES("Activity count", Comparator.comparingInt(AccountSummary::activityCount));

        private final String label;
        private final Comparator<AccountSummary> comparator;

        AccountSort(String label, Comparator<AccountSummary> comparator) {
            this.label = label;
            this.comparator = comparator;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final AdminData data;
    private final FileHandler fileHandler;

    public UserManagementController(AdminData data, FileHandler fileHandler) {
        this.data = data;
        this.fileHandler = fileHandler;
    }

    // ================================================================ read

    /** Every account in registration order. */
    public List<AccountSummary> getAccounts() {
        data.getOperations().requireAdmin();
        List<AccountSummary> summaries = new ArrayList<>();
        for (User user : data.registeredAccounts()) {
            summaries.add(summarize(user));
        }
        return summaries;
    }

    /** One account, or null when it no longer exists. */
    public AccountSummary getAccount(String username) {
        for (AccountSummary account : getAccounts()) {
            if (account.username().equals(username)) {
                return account;
            }
        }
        return null;
    }

    /**
     * Accounts whose number, username or name contains the text (linear search), sorted with
     * merge sort. The sort is stable, so equal accounts stay in registration order.
     */
    public List<AccountSummary> findAccounts(String text, AccountSort sort, boolean ascending) {
        String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        List<AccountSummary> matches = new ArrayList<>();
        for (AccountSummary account : getAccounts()) {
            if (String.valueOf(account.id()).equals(needle) || account.username().contains(needle)
                    || account.displayName().toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(account);
            }
        }
        return SortUtil.mergeSort(matches, ascending ? sort.comparator : sort.comparator.reversed());
    }

    private AccountSummary summarize(User user) {
        Workspace workspace = data.getWorkspace(user.getUsername());
        int count = user.isAdmin() ? 0 : AccountSummary.UNAVAILABLE; // administrators keep no records
        int completed = 0;
        int minutes = 0;
        if (workspace != null) {
            count = workspace.getActivityCount();
            for (Activity activity : workspace.getActivities()) {
                if (activity.isCompleted()) {
                    completed++;
                    minutes += activity.getDurationMinutes();
                }
            }
        }
        return new AccountSummary(user.getId(), user.getUsername(), user.getDisplayName(), user.getRole(),
                user.getCreatedAt(), user.isActive(), count, completed, minutes,
                workspace == null ? 0 : workspace.getGoals().size(),
                workspace == null ? 0 : workspace.getCategories().size());
    }

    // ================================================================ change

    /** Activates or deactivates an ordinary account. Its records are kept either way. */
    public void setActive(String username, boolean active) throws IOException {
        data.getOperations().run(active ? Action.ACCOUNT_ACTIVATED : Action.ACCOUNT_DEACTIVATED,
                AuditEntry.account(username), () -> {
                    requireOrdinaryAccount(username);
                    data.getAccounts().setActive(username, active);
                });
        data.fireDataChanged();
    }

    /**
     * Permanently deletes an ordinary account and its records. The folder is set aside first,
     * then the account is removed, then the files are deleted; if the account cannot be removed
     * the folder goes back.
     *
     * @param confirmation must be the username, typed by the administrator
     */
    public void deleteAccount(String username, String confirmation) throws IOException {
        data.getOperations().requireAdmin();
        if (confirmation == null || !confirmation.trim().equalsIgnoreCase(username)) {
            throw new ValidationException(Validator.FIELD_USERNAME,
                    "Type the username \u201C" + username + "\u201D exactly to confirm.");
        }
        data.getOperations().run(Action.ACCOUNT_DELETED, AuditEntry.account(username), () -> {
            requireOrdinaryAccount(username);
            fileHandler.setAsideUserData(username);
            try {
                data.getAccounts().remove(username);
            } catch (IOException | RuntimeException e) {
                fileHandler.restoreUserData(username);
                throw e;
            }
        });
        data.close(username);
        try {
            fileHandler.discardUserData(username);
        } catch (IOException e) {
            // the account is gone and nobody can open the folder; the next start removes it
            System.err.println("Files of the deleted account are removed at the next start: " + e.getMessage());
        }
        data.fireDataChanged();
    }

    private void requireOrdinaryAccount(String username) throws IOException {
        User account = data.getAccounts().find(username);
        if (account == null) {
            throw new IllegalArgumentException("This account no longer exists.");
        }
        if (account.isAdmin()) {
            throw new AuthorizationException("Administrator accounts cannot be deactivated or deleted here, so this "
                    + "computer always keeps an administrator.");
        }
    }
}
