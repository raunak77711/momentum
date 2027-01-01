package momentum.model;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.Stack;

/**
 * All data of the signed-in user, held in memory while the app runs.
 * <p>
 * This is the single authoritative source of application state: controllers change it
 * (and then save it through FileHandler); views only read it through controllers and
 * listen for changes. It is also where the assessed data structures live:
 * <ul>
 *   <li>{@code ArrayList<Activity>} - the master activity list (fast index access, append, traversal)</li>
 *   <li>{@code Queue<Activity>} - inside {@link RecentActivityQueue}, the five newest records (FIFO)</li>
 *   <li>{@code Stack<UndoAction>} - reversible changes, undone newest first (LIFO)</li>
 *   <li>{@code HashSet<String>} - normalised category names for O(1) duplicate checks</li>
 *   <li>{@code LinkedList<Milestone>} - inside each {@link Goal}</li>
 * </ul>
 */
public class Workspace {

    private final User user;

    private final ArrayList<Activity> activities = new ArrayList<>();
    private final ArrayList<Category> categories = new ArrayList<>();
    private final HashSet<String> categoryNames = new HashSet<>();
    private final ArrayList<Goal> goals = new ArrayList<>();
    private final RecentActivityQueue recentActivities = new RecentActivityQueue();
    private final Stack<UndoAction> undoStack = new Stack<>();
    private final List<DataChangeListener> listeners = new ArrayList<>();

    private int nextActivityId = 1;
    private int nextCategoryId = 1;
    private int nextGoalId = 1;
    private int nextMilestoneId = 1;
    private boolean sampleDataSeeded;

    public Workspace(User user) {
        this.user = user;
    }

    public User getUser() {
        return user;
    }

    // ================================================================ activities (ArrayList)

    /** Read-only view of the master list; modify it through the methods below. */
    public List<Activity> getActivities() {
        return Collections.unmodifiableList(activities);
    }

    public int getActivityCount() {
        return activities.size();
    }

    /** Linear traversal by id; returns null when there is no such activity. */
    public Activity findActivity(int id) {
        int index = indexOfActivity(id);
        return index < 0 ? null : activities.get(index);
    }

    /** Position of the activity with this id in the ArrayList, or -1. */
    public int indexOfActivity(int id) {
        for (int i = 0; i < activities.size(); i++) {
            if (activities.get(i).getId() == id) {
                return i;
            }
        }
        return -1;
    }

    /** Adds a newly created activity at the end of the list and to the recent queue. */
    public void addActivity(Activity activity) {
        activities.add(activity);
        recentActivities.add(activity);
        noteActivityId(activity.getId());
    }

    /** Adds an activity read from disk. The recent queue is restored separately. */
    public void loadActivity(Activity activity) {
        activities.add(activity);
        noteActivityId(activity.getId());
    }

    /**
     * Puts an activity back at a given position (used to undo a delete, so the record
     * returns to the same row it was removed from), then refreshes the recent queue.
     */
    public void insertActivity(int index, Activity activity) {
        int safeIndex = Math.max(0, Math.min(index, activities.size()));
        activities.add(safeIndex, activity);
        noteActivityId(activity.getId());
        recentActivities.rebuild(activities);
    }

    /** Removes the activity with this id; returns it, or null when it does not exist. */
    public Activity removeActivity(int id) {
        int index = indexOfActivity(id);
        if (index < 0) {
            return null;
        }
        Activity removed = activities.remove(index);
        if (recentActivities.remove(removed)) {
            // keep showing five records: let the next-newest one move back into the queue
            recentActivities.rebuild(activities);
        }
        return removed;
    }

    public int takeNextActivityId() {
        return nextActivityId++;
    }

    private void noteActivityId(int id) {
        nextActivityId = Math.max(nextActivityId, id + 1);
    }

    // ================================================================ recent activities (Queue)

    public RecentActivityQueue getRecentActivities() {
        return recentActivities;
    }

    // ================================================================ undo (Stack)

    public void pushUndo(UndoAction action) {
        undoStack.push(action);
    }

    /** Removes and returns the most recent action, or null when there is nothing to undo. */
    public UndoAction popUndo() {
        return undoStack.isEmpty() ? null : undoStack.pop();
    }

    /** The action that the next undo would reverse, or null. */
    public UndoAction peekUndo() {
        return undoStack.isEmpty() ? null : undoStack.peek();
    }

    public int getUndoDepth() {
        return undoStack.size();
    }

    public void clearUndo() {
        undoStack.clear();
    }

    // ================================================================ categories (ArrayList + HashSet)

    public List<Category> getCategories() {
        return Collections.unmodifiableList(categories);
    }

    public Category findCategory(int id) {
        for (Category category : categories) {
            if (category.getId() == id) {
                return category;
            }
        }
        return null;
    }

    public Category findCategoryByName(String name) {
        String key = Category.normalize(name);
        for (Category category : categories) {
            if (Category.normalize(category.getName()).equals(key)) {
                return category;
            }
        }
        return null;
    }

    /** O(1) duplicate check through the HashSet of normalised names. */
    public boolean isCategoryNameTaken(String name) {
        return categoryNames.contains(Category.normalize(name));
    }

    /** Read-only view of the normalised names, e.g. for tests and the viva demo. */
    public Set<String> getCategoryNameSet() {
        return Collections.unmodifiableSet(categoryNames);
    }

    public void addCategory(Category category) {
        categories.add(category);
        categoryNames.add(Category.normalize(category.getName()));
        nextCategoryId = Math.max(nextCategoryId, category.getId() + 1);
    }

    /** Renames a category and keeps the HashSet in step (old key out, new key in). */
    public void renameCategory(Category category, String newName) {
        categoryNames.remove(Category.normalize(category.getName()));
        category.setName(newName);
        categoryNames.add(Category.normalize(newName));
    }

    public void removeCategory(Category category) {
        categories.remove(category);
        categoryNames.remove(Category.normalize(category.getName()));
    }

    public int takeNextCategoryId() {
        return nextCategoryId++;
    }

    // ================================================================ goals

    public List<Goal> getGoals() {
        return Collections.unmodifiableList(goals);
    }

    public Goal findGoal(int id) {
        for (Goal goal : goals) {
            if (goal.getId() == id) {
                return goal;
            }
        }
        return null;
    }

    public void addGoal(Goal goal) {
        goals.add(goal);
        nextGoalId = Math.max(nextGoalId, goal.getId() + 1);
        for (Milestone milestone : goal.getMilestones()) {
            noteMilestoneId(milestone.getId());
        }
    }

    public void removeGoal(Goal goal) {
        goals.remove(goal);
    }

    public int takeNextGoalId() {
        return nextGoalId++;
    }

    public int takeNextMilestoneId() {
        return nextMilestoneId++;
    }

    public void noteMilestoneId(int id) {
        nextMilestoneId = Math.max(nextMilestoneId, id + 1);
    }

    // ================================================================ id counters (persistence)

    public int getNextActivityId() {
        return nextActivityId;
    }

    public int getNextCategoryId() {
        return nextCategoryId;
    }

    public int getNextGoalId() {
        return nextGoalId;
    }

    public int getNextMilestoneId() {
        return nextMilestoneId;
    }

    /**
     * Restores the saved counters. Counters only ever move forward, so an id that was
     * used by a deleted record is never handed out again.
     */
    public void restoreCounters(int activityId, int categoryId, int goalId, int milestoneId) {
        nextActivityId = Math.max(nextActivityId, activityId);
        nextCategoryId = Math.max(nextCategoryId, categoryId);
        nextGoalId = Math.max(nextGoalId, goalId);
        nextMilestoneId = Math.max(nextMilestoneId, milestoneId);
    }

    public boolean isSampleDataSeeded() {
        return sampleDataSeeded;
    }

    public void setSampleDataSeeded(boolean sampleDataSeeded) {
        this.sampleDataSeeded = sampleDataSeeded;
    }

    // ================================================================ change notification

    public void addChangeListener(DataChangeListener listener) {
        listeners.add(listener);
    }

    public void removeChangeListener(DataChangeListener listener) {
        listeners.remove(listener);
    }

    /** Tells every listening view that the data has changed. */
    public void fireDataChanged() {
        for (DataChangeListener listener : new ArrayList<>(listeners)) {
            listener.onDataChanged();
        }
    }
}
