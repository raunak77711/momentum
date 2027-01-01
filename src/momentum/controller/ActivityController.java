package momentum.controller;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.DataChangeListener;
import momentum.model.Goal;
import momentum.model.Priority;
import momentum.model.UndoAction;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.FileHandler;
import momentum.util.SampleData;
import momentum.util.ValidationException;
import momentum.util.Validator;

/**
 * Business logic for activities: create, read, update, delete, undo, filter, search and sort.
 * <p>
 * Every change follows the same steps: validate, change the Workspace, save to disk, push an
 * {@link UndoAction} onto the stack, notify the views. If saving fails the in-memory change
 * is reversed, so the screen never shows data that is not on disk.
 * <p>
 * {@link #beforeChange()} and {@link #afterChange} are empty here. AdminActivityController
 * overrides them to check permissions and write the audit log around the same operations.
 */
public class ActivityController {

    private final Workspace workspace;
    private final FileHandler fileHandler;
    private final Clock clock;

    public ActivityController(Workspace workspace, FileHandler fileHandler, Clock clock) {
        this.workspace = workspace;
        this.fileHandler = fileHandler;
        this.clock = clock;
    }

    // ================================================================ read

    /** All activities in stored order (read-only). */
    public List<Activity> getAllActivities() {
        return workspace.getActivities();
    }

    public Activity findActivity(int id) {
        return workspace.findActivity(id);
    }

    /** The five most recently added activities, newest first (from the Queue). */
    public List<Activity> getRecentActivities() {
        return workspace.getRecentActivities().newestFirst();
    }

    public String getCategoryName(int categoryId) {
        Category category = workspace.findCategory(categoryId);
        return category == null ? "Unknown" : category.getName();
    }

    /** Goal title, or an empty string when the activity has no goal. */
    public String getGoalTitle(int goalId) {
        Goal goal = workspace.findGoal(goalId);
        return goal == null ? "" : goal.getTitle();
    }

    public List<Category> getCategories() {
        return workspace.getCategories();
    }

    public List<Goal> getGoals() {
        return workspace.getGoals();
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Lets a view be told when activity data changes (it never touches the Workspace directly). */
    public void addChangeListener(DataChangeListener listener) {
        workspace.addChangeListener(listener);
    }

    public void removeChangeListener(DataChangeListener listener) {
        workspace.removeChangeListener(listener);
    }

    // ================================================================ hooks for subclasses

    /** Called before anything is changed; may throw AuthorizationException to refuse the change. */
    protected void beforeChange() {
        // the owner may always change their own records
    }

    /**
     * Called after a change was saved, or after it was reversed because saving failed.
     *
     * @param undone true when the change was an undo of {@code action}
     */
    protected void afterChange(UndoAction action, boolean undone, boolean saved) {
        // nothing to do for the owner's own records
    }

    /** Name of the account the records belong to, e.g. "@sam", or null when they are your own. */
    public String getOwnerLabel() {
        return null;
    }

    // ================================================================ create / update / delete

    public Activity createActivity(ActivityForm form) throws IOException {
        beforeChange();
        Activity values = validate(form, 0, null, false);
        Activity created = new Activity(workspace.takeNextActivityId(), values.getTitle(), values.getDescription(),
                values.getCategoryId(), values.getDate(), values.getDurationMinutes(), values.getPriority(),
                values.getStatus(), values.getGoalId(), now(), false);
        workspace.addActivity(created);
        commit(UndoAction.forCreate(created, getCategoryName(created.getCategoryId())));
        return created;
    }

    public Activity updateActivity(int id, ActivityForm form) throws IOException {
        beforeChange();
        Activity existing = requireActivity(id);
        Activity values = validate(form, id, existing.getCreatedAt(), existing.isSample());
        if (sameDetails(existing, values)) {
            return existing; // nothing changed: no save and no undo entry
        }
        Activity before = existing.copy();
        existing.copyDetailsFrom(values);
        commit(UndoAction.forUpdate(before, getCategoryName(before.getCategoryId())));
        return existing;
    }

    /** Quick status change, e.g. "Mark complete" on the home screen. Undoable like any edit. */
    public Activity changeStatus(int id, ActivityStatus status) throws IOException {
        Activity existing = requireActivity(id);
        return updateActivity(id, new ActivityForm(existing.getTitle(), existing.getDescription(),
                existing.getCategoryId(), existing.getDate().toString(),
                String.valueOf(existing.getDurationMinutes()), existing.getPriority(), status, existing.getGoalId()));
    }

    public Activity deleteActivity(int id) throws IOException {
        beforeChange();
        int index = workspace.indexOfActivity(id);
        if (index < 0) {
            throw new IllegalArgumentException("This activity no longer exists.");
        }
        Activity removed = workspace.removeActivity(id);
        commit(UndoAction.forDelete(removed, index, getCategoryName(removed.getCategoryId())));
        return removed;
    }

    /** Saves the change; on success records it for undo, otherwise reverses it. */
    private void commit(UndoAction action) throws IOException {
        try {
            fileHandler.saveActivities(workspace);
        } catch (IOException | AuthorizationException e) {
            revert(action);
            afterChange(action, false, false);
            throw e;
        }
        workspace.pushUndo(action);
        afterChange(action, false, true);
        workspace.fireDataChanged();
    }

    // ================================================================ undo (Stack)

    public boolean canUndo() {
        return workspace.peekUndo() != null;
    }

    /** Description of the change the next undo would reverse, or null. */
    public String describeNextUndo() {
        UndoAction next = workspace.peekUndo();
        return next == null ? null : next.describe();
    }

    public int getUndoDepth() {
        return workspace.getUndoDepth();
    }

    /**
     * Reverses the most recent change (pop from the Stack). Can be called repeatedly to
     * walk back through several changes.
     *
     * @return the action that was undone, or null if there was nothing to undo
     */
    public UndoAction undo() throws IOException {
        beforeChange();
        UndoAction action = workspace.popUndo();
        if (action == null) {
            return null;
        }
        Activity current = workspace.findActivity(action.getActivityId());
        Activity currentCopy = current == null ? null : current.copy();
        boolean categoryRestored = revert(action);
        try {
            if (categoryRestored) {
                fileHandler.saveCategories(workspace);
            }
            fileHandler.saveActivities(workspace);
        } catch (IOException | AuthorizationException e) {
            reapply(action, currentCopy);
            workspace.pushUndo(action);
            afterChange(action, true, false);
            throw e;
        }
        afterChange(action, true, true);
        workspace.fireDataChanged();
        return action;
    }

    /**
     * Applies the opposite of an action to the Workspace.
     *
     * @return true when a deleted category had to be restored for the record
     */
    private boolean revert(UndoAction action) {
        Activity snapshot = action.getSnapshot();
        switch (action.getType()) {
            case CREATE:
                workspace.removeActivity(snapshot.getId());
                return false;
            case UPDATE: {
                boolean restored = restoreReferences(snapshot, action.getCategoryName());
                workspace.findActivity(snapshot.getId()).copyDetailsFrom(snapshot);
                return restored;
            }
            case DELETE:
            default: {
                boolean restored = restoreReferences(snapshot, action.getCategoryName());
                workspace.insertActivity(action.getIndex(), snapshot);
                return restored;
            }
        }
    }

    /** Puts an undone action back if saving the undo failed. */
    private void reapply(UndoAction action, Activity stateBeforeUndo) {
        switch (action.getType()) {
            case CREATE:
                workspace.insertActivity(workspace.getActivityCount(), stateBeforeUndo);
                break;
            case UPDATE:
                workspace.findActivity(action.getActivityId()).copyDetailsFrom(stateBeforeUndo);
                break;
            case DELETE:
            default:
                workspace.removeActivity(action.getActivityId());
        }
    }

    /**
     * Makes sure a record that is being restored still points at things that exist.
     * A deleted category is re-created under its old name; a deleted goal link is cleared.
     */
    private boolean restoreReferences(Activity snapshot, String categoryName) {
        if (snapshot.hasGoal() && workspace.findGoal(snapshot.getGoalId()) == null) {
            snapshot.setGoalId(Activity.NO_GOAL);
        }
        if (workspace.findCategory(snapshot.getCategoryId()) != null) {
            return false;
        }
        Category sameName = workspace.findCategoryByName(categoryName);
        if (sameName != null) {
            snapshot.setCategoryId(sameName.getId());
            return false;
        }
        workspace.addCategory(new Category(snapshot.getCategoryId(), categoryName));
        return true;
    }

    // ================================================================ filter, search, sort

    /**
     * Runs the activity table pipeline on a copy of the data: filter (linear traversal),
     * then search (binary or linear), then merge sort. The master ArrayList is never reordered.
     *
     * @throws ValidationException if an exact date search is not a valid date
     */
    public QueryResult<Activity> query(ActivityQuery query) {
        List<Activity> filtered = new ArrayList<>();
        for (Activity activity : workspace.getActivities()) {
            boolean categoryOk = query.categoryId() == 0 || activity.getCategoryId() == query.categoryId();
            boolean statusOk = query.status() == null || activity.getStatus() == query.status();
            if (categoryOk && statusOk) {
                filtered.add(activity);
            }
        }

        return SearchPipeline.run(filtered, activity -> activity, query, workspace.getActivityCount());
    }

    // ================================================================ sample data

    public int countSampleRecords() {
        int count = 0;
        for (Activity activity : workspace.getActivities()) {
            if (activity.isSample()) {
                count++;
            }
        }
        for (Goal goal : workspace.getGoals()) {
            if (goal.isSample()) {
                count++;
            }
        }
        return count;
    }

    /**
     * Deletes the demonstration activities and goals. The undo history is cleared because
     * its snapshots could otherwise bring sample records back.
     */
    public int removeSampleRecords() throws IOException {
        int removed = SampleData.removeSampleRecords(workspace);
        workspace.clearUndo();
        fileHandler.saveGoals(workspace);
        fileHandler.saveActivities(workspace);
        workspace.fireDataChanged();
        return removed;
    }

    // ================================================================ validation

    /**
     * Validates every form field in the order they appear on screen and returns a temporary
     * Activity holding the clean values.
     */
    private Activity validate(ActivityForm form, int id, LocalDateTime createdAt, boolean sample) {
        String title = Validator.validateTitle(form.title());
        String description = Validator.validateDescription(form.description());
        if (form.categoryId() == 0) {
            throw new ValidationException(Validator.FIELD_CATEGORY, "Choose a category for this activity.");
        }
        if (workspace.findCategory(form.categoryId()) == null) {
            throw new ValidationException(Validator.FIELD_CATEGORY,
                    "The selected category no longer exists. Choose another one.");
        }
        LocalDate date = Validator.parseDate(form.dateText(), Validator.FIELD_DATE, "Activity date");
        int minutes = Validator.parseDuration(form.durationText());
        Priority priority = form.priority();
        if (priority == null) {
            throw new ValidationException("priority", "Choose a priority.");
        }
        ActivityStatus status = form.status();
        if (status == null) {
            throw new ValidationException("status", "Choose a status.");
        }
        Validator.validateActivityDate(date, status, today());
        if (form.goalId() != Activity.NO_GOAL && workspace.findGoal(form.goalId()) == null) {
            throw new ValidationException(Validator.FIELD_GOAL, "The selected goal no longer exists.");
        }
        return new Activity(id, title, description, form.categoryId(), date, minutes, priority, status,
                form.goalId(), createdAt, sample);
    }

    private Activity requireActivity(int id) {
        Activity activity = workspace.findActivity(id);
        if (activity == null) {
            throw new IllegalArgumentException("This activity no longer exists.");
        }
        return activity;
    }

    private static boolean sameDetails(Activity a, Activity b) {
        return a.getTitle().equals(b.getTitle()) && a.getDescription().equals(b.getDescription())
                && a.getCategoryId() == b.getCategoryId() && a.getDate().equals(b.getDate())
                && a.getDurationMinutes() == b.getDurationMinutes() && a.getPriority() == b.getPriority()
                && a.getStatus() == b.getStatus() && a.getGoalId() == b.getGoalId();
    }

    private LocalDateTime now() {
        return LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS);
    }
}
