package momentum.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import momentum.model.Role;
import momentum.model.User;
import momentum.util.AuthorizationException;
import momentum.util.FileHandler;
import momentum.util.LoadReport;

/**
 * The accounts on this computer: an {@code ArrayList<User>} in the order they registered and
 * a {@code HashSet<String>} of the names in use for O(1) duplicate checks.
 * <p>
 * The rules that must hold whoever asks are enforced here:
 * <ul>
 *   <li>{@link #addUser} only accepts ordinary accounts;</li>
 *   <li>{@link #addAdministrator} only works while there is no active administrator;</li>
 *   <li>the last active administrator can be neither deactivated nor removed;</li>
 *   <li>no method changes the role of an existing account.</li>
 * </ul>
 * Every change is saved at once and reversed if saving fails. The methods that change
 * something are only visible inside this package, so no screen can call them.
 */
public class AccountRegistry {

    private final FileHandler fileHandler;
    private final ArrayList<User> users = new ArrayList<>();
    private final HashSet<String> namesInUse = new HashSet<>();
    private int nextId = 1;
    private boolean loaded;
    private boolean damaged;

    AccountRegistry(FileHandler fileHandler) {
        this.fileHandler = fileHandler;
    }

    /**
     * Reads users.csv, and upgrades it if it is still in the format without roles. The old
     * file is kept as users.csv.before-roles-(time). If the upgrade cannot be saved the
     * accounts still work, and it is tried again with the next change or the next start.
     *
     * @return problems found while reading
     */
    LoadReport load() throws IOException {
        LoadReport report = new LoadReport();
        List<User> stored = fileHandler.loadUsers(report);
        damaged = report.hasWarnings();
        setUsers(stored);
        nextId = fileHandler.loadNextUserId();
        for (User user : users) {
            nextId = Math.max(nextId, user.getId() + 1);
        }
        loaded = true;
        try {
            if (fileHandler.usersNeedMigration()) {
                fileHandler.saveUsers(users);
            }
            if (!damaged) {
                fileHandler.finishInterruptedDeletions(usernames());
            }
        } catch (IOException e) {
            report.addWarning("The account files could not be brought up to date and will be tried again: "
                    + e.getMessage());
        }
        return report;
    }

    private void loadIfNeeded() throws IOException {
        if (!loaded) {
            load();
        }
    }

    // ================================================================ read

    /** All accounts in registration order (read-only). */
    List<User> getAll() throws IOException {
        loadIfNeeded();
        return Collections.unmodifiableList(users);
    }

    /** The account with this username, or null. */
    User find(String username) throws IOException {
        loadIfNeeded();
        return findLoaded(username);
    }

    /** Like {@link #find}, for code that runs after sign-in, when the accounts are already loaded. */
    User findLoaded(String username) {
        for (User user : users) {
            if (user.getUsername().equals(username)) {
                return user;
            }
        }
        return null;
    }

    boolean isUsernameTaken(String username) throws IOException {
        loadIfNeeded();
        return namesInUse.contains(FileHandler.folderName(username));
    }

    boolean hasActiveAdministrator() throws IOException {
        loadIfNeeded();
        return countActiveAdministrators() > 0;
    }

    /** True when part of users.csv could not be read, so an account may be missing from the list. */
    boolean isDamaged() throws IOException {
        loadIfNeeded();
        return damaged;
    }

    private int countActiveAdministrators() {
        int count = 0;
        for (User user : users) {
            if (user.isAdmin() && user.isActive()) {
                count++;
            }
        }
        return count;
    }

    private Set<String> usernames() {
        Set<String> names = new HashSet<>();
        for (User user : users) {
            names.add(user.getUsername());
        }
        return names;
    }

    // ================================================================ change

    /** Adds an ordinary account; returns it with its new number. */
    User addUser(User account) throws IOException {
        if (account.getRole() != Role.USER) {
            throw new AuthorizationException("Registration can only create ordinary accounts.");
        }
        return add(account);
    }

    /** Adds the administrator, only while this computer has no active one. */
    User addAdministrator(User account) throws IOException {
        if (hasActiveAdministrator()) {
            throw new AuthorizationException("This computer already has an administrator.");
        }
        return add(account);
    }

    private User add(User account) throws IOException {
        if (isUsernameTaken(account.getUsername())) {
            throw new IllegalArgumentException("The username is already taken.");
        }
        User numbered = account.withId(nextId);
        // the counter is saved first: if saving the account fails, a number is skipped, never reused
        fileHandler.saveNextUserId(nextId + 1);
        nextId++;
        List<User> changed = new ArrayList<>(users);
        changed.add(numbered);
        saveAndUse(changed);
        return numbered;
    }

    User setActive(String username, boolean active) throws IOException {
        User account = require(username);
        if (!active) {
            protectLastAdministrator(account);
        }
        User updated = account.withActive(active);
        List<User> changed = new ArrayList<>(users);
        changed.set(changed.indexOf(account), updated);
        saveAndUse(changed);
        return updated;
    }

    void remove(String username) throws IOException {
        User account = require(username);
        protectLastAdministrator(account);
        List<User> changed = new ArrayList<>(users);
        changed.remove(account);
        saveAndUse(changed);
    }

    private User require(String username) throws IOException {
        User account = find(username);
        if (account == null) {
            throw new IllegalArgumentException("This account no longer exists.");
        }
        return account;
    }

    private void protectLastAdministrator(User account) {
        if (account.isAdmin() && account.isActive() && countActiveAdministrators() == 1) {
            throw new AuthorizationException("This is the last active administrator, so it cannot be deactivated "
                    + "or deleted.");
        }
    }

    /** Saves the changed list first. Memory is only updated when that worked, so both always agree. */
    private void saveAndUse(List<User> changed) throws IOException {
        fileHandler.saveUsers(changed);
        setUsers(changed);
    }

    private void setUsers(List<User> newUsers) {
        List<User> copy = new ArrayList<>(newUsers);
        users.clear();
        users.addAll(copy);
        namesInUse.clear();
        for (User user : users) {
            namesInUse.add(FileHandler.folderName(user.getUsername()));
        }
    }
}
