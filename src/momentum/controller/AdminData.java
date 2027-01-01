package momentum.controller;

import java.io.IOException;
import java.time.Clock;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Stack;

import momentum.model.Activity;
import momentum.model.ActivityRecord;
import momentum.model.Category;
import momentum.model.DataChangeListener;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.LoadReport;

/**
 * The records of every ordinary account while an administrator is signed in: one
 * {@link Workspace} per account, found by username in a {@code HashMap}. All pages of the
 * Admin Console work on these same objects, so a change on one page is seen by the others.
 */
public class AdminData {

    private final AccountRegistry accounts;
    private final FileHandler fileHandler;
    private final Clock clock;
    private final AuthorizationService authorization;
    private final AdminOperations operations;

    private final Map<String, Workspace> workspaces = new HashMap<>();
    private final Map<String, AdminActivityController> activityControllers = new HashMap<>();
    private final Map<String, AdminCategoryController> categoryControllers = new HashMap<>();
    /** Owners of the changed records, latest on top: whose undo Stack holds the latest change. */
    private final Stack<String> changedOwners = new Stack<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    public AdminData(AuthController auth, FileHandler fileHandler, Clock clock) {
        this.accounts = auth.getAccounts();
        this.authorization = auth.getAuthorization();
        this.operations = new AdminOperations(authorization, auth.getAuditLog());
        this.fileHandler = fileHandler;
        this.clock = clock;
    }

    /**
     * Reads the records of all ordinary accounts from disk. If the files of one account cannot
     * be read, that account is left out (and reported) rather than shown as empty, because
     * saving an empty list would destroy its records.
     */
    public LoadReport loadAll() throws IOException {
        authorization.requireAdmin();
        LoadReport report = accounts.load();
        workspaces.clear();
        activityControllers.clear();
        categoryControllers.clear();
        changedOwners.clear();
        for (User user : accounts.getAll()) {
            if (!user.isAdmin()) {
                open(user, report);
            }
        }
        return report;
    }

    private void open(User user, LoadReport report) {
        String owner = user.getUsername();
        Workspace workspace = new Workspace(user);
        LoadReport own = new LoadReport();
        try {
            fileHandler.loadWorkspace(workspace, own);
        } catch (IOException e) {
            report.addWarning("The records of @" + owner + " could not be read and are not shown: " + e.getMessage());
            return;
        }
        for (String warning : own.getWarnings()) {
            report.addWarning("@" + owner + ": " + warning);
        }
        workspace.addChangeListener(this::fireDataChanged);
        workspaces.put(owner, workspace);
        activityControllers.put(owner,
                new AdminActivityController(workspace, fileHandler, clock, operations, this::noteChange));
        categoryControllers.put(owner, new AdminCategoryController(workspace, fileHandler, operations));
    }

    /** Forgets the records of an account that has been deleted. */
    void close(String owner) {
        workspaces.remove(owner);
        activityControllers.remove(owner);
        categoryControllers.remove(owner);
        changedOwners.removeIf(name -> name.equals(owner));
    }

    AdminOperations getOperations() {
        return operations;
    }

    AccountRegistry getAccounts() {
        return accounts;
    }

    // ================================================================ read

    /** Usernames of the accounts whose records are available, in registration order. */
    public List<String> getOwners() {
        authorization.requireAdmin();
        List<String> owners = new ArrayList<>();
        for (User user : registeredAccounts()) {
            if (workspaces.containsKey(user.getUsername())) {
                owners.add(user.getUsername());
            }
        }
        return owners;
    }

    /** All accounts, administrators included, in registration order. */
    List<User> registeredAccounts() {
        try {
            return accounts.getAll();
        } catch (IOException e) {
            return Collections.emptyList(); // not reached: the accounts were read at sign-in
        }
    }

    /** The records of one account, or null when they are not available. */
    Workspace getWorkspace(String owner) {
        authorization.requireAdmin();
        return workspaces.get(owner);
    }

    /** The controller for one account's activity records. */
    public ActivityController activitiesOf(String owner) {
        authorization.requireAdmin();
        return require(activityControllers.get(owner), owner);
    }

    /** The controller for one account's categories. */
    public CategoryController categoriesOf(String owner) {
        authorization.requireAdmin();
        return require(categoryControllers.get(owner), owner);
    }

    private static <T> T require(T controller, String owner) {
        if (controller == null) {
            throw new IllegalArgumentException("The records of @" + owner + " are not available.");
        }
        return controller;
    }

    /** Every activity record of every account, with its owner (an ArrayList, grouped by account). */
    public List<ActivityRecord> getAllRecords() {
        List<ActivityRecord> records = new ArrayList<>();
        for (String owner : getOwners()) {
            Workspace workspace = workspaces.get(owner);
            Map<Integer, String> names = new HashMap<>();
            for (Category category : workspace.getCategories()) {
                names.put(category.getId(), category.getName());
            }
            for (Activity activity : workspace.getActivities()) {
                records.add(new ActivityRecord(owner, activity, names.getOrDefault(activity.getCategoryId(), "Unknown")));
            }
        }
        return records;
    }

    // ================================================================ undo (Stack)

    private void noteChange(String owner, boolean undone) {
        if (undone) {
            int latest = changedOwners.lastIndexOf(owner);
            if (latest >= 0) {
                changedOwners.remove(latest);
            }
        } else {
            changedOwners.push(owner);
        }
    }

    /**
     * The account whose record was changed last in this session, or null when nothing can be
     * undone. Undo of that account's controller reverses exactly that change.
     */
    public String ownerOfLastChange() {
        return changedOwners.isEmpty() ? null : changedOwners.peek();
    }

    // ================================================================ change notification

    public void addChangeListener(DataChangeListener listener) {
        listeners.add(listener);
    }

    /** Tells the console that records or accounts have changed, so the visible page recalculates. */
    void fireDataChanged() {
        for (DataChangeListener listener : new ArrayList<>(listeners)) {
            listener.onDataChanged();
        }
    }
}
