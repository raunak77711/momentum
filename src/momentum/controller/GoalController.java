package momentum.controller;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

import momentum.model.Activity;
import momentum.model.Goal;
import momentum.model.Milestone;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.FileHandler;
import momentum.util.Validator;

/**
 * Goals and their ordered milestones (a LinkedList inside each Goal): create, edit,
 * delete, add, rename, remove, reorder and complete.
 */
public class GoalController {

    private final Workspace workspace;
    private final FileHandler fileHandler;
    private final Clock clock;

    public GoalController(Workspace workspace, FileHandler fileHandler, Clock clock) {
        this.workspace = workspace;
        this.fileHandler = fileHandler;
        this.clock = clock;
    }

    public List<Goal> getGoals() {
        return workspace.getGoals();
    }

    public Goal findGoal(int id) {
        return workspace.findGoal(id);
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    /** Activities linked to the goal, found by traversing the activity list. */
    public List<Activity> getLinkedActivities(int goalId) {
        List<Activity> linked = new ArrayList<>();
        for (Activity activity : workspace.getActivities()) {
            if (activity.getGoalId() == goalId) {
                linked.add(activity);
            }
        }
        return linked;
    }

    // ================================================================ goals

    public Goal createGoal(String title, String description, String targetDateText) throws IOException {
        String cleanTitle = Validator.validateGoalTitle(title);
        String cleanDescription = Validator.validateDescription(description);
        LocalDate target = Validator.parseDate(targetDateText, Validator.FIELD_TARGET_DATE, "Target date");
        Validator.validateGoalTargetDate(target, today());
        Goal goal = new Goal(workspace.takeNextGoalId(), cleanTitle, cleanDescription, target,
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS), false);
        workspace.addGoal(goal);
        saveGoals(() -> workspace.removeGoal(goal));
        return goal;
    }

    public void updateGoal(int id, String title, String description, String targetDateText) throws IOException {
        Goal goal = requireGoal(id);
        String cleanTitle = Validator.validateGoalTitle(title);
        String cleanDescription = Validator.validateDescription(description);
        LocalDate target = Validator.parseDate(targetDateText, Validator.FIELD_TARGET_DATE, "Target date");
        Validator.validateGoalTargetDate(target, today());
        String oldTitle = goal.getTitle();
        String oldDescription = goal.getDescription();
        LocalDate oldTarget = goal.getTargetDate();
        goal.setTitle(cleanTitle);
        goal.setDescription(cleanDescription);
        goal.setTargetDate(target);
        saveGoals(() -> {
            goal.setTitle(oldTitle);
            goal.setDescription(oldDescription);
            goal.setTargetDate(oldTarget);
        });
    }

    /** Deletes a goal; activities linked to it are kept but no longer linked. */
    public void deleteGoal(int id) throws IOException {
        Goal goal = requireGoal(id);
        List<Activity> linked = getLinkedActivities(id);
        for (Activity activity : linked) {
            activity.setGoalId(Activity.NO_GOAL);
        }
        workspace.removeGoal(goal);
        try {
            fileHandler.saveGoals(workspace);
            fileHandler.saveActivities(workspace);
        } catch (IOException | AuthorizationException e) {
            workspace.addGoal(goal);
            for (Activity activity : linked) {
                activity.setGoalId(id);
            }
            throw e;
        }
        workspace.fireDataChanged();
    }

    // ================================================================ milestones (LinkedList)

    /**
     * Adds a milestone.
     *
     * @param position where to insert it (0 = first); a negative value appends it at the end
     */
    public Milestone addMilestone(int goalId, String title, int position) throws IOException {
        Goal goal = requireGoal(goalId);
        Milestone milestone = new Milestone(workspace.takeNextMilestoneId(), Validator.validateMilestoneTitle(title), false);
        if (position < 0) {
            goal.addMilestone(milestone);
        } else {
            goal.insertMilestone(position, milestone);
        }
        saveGoals(() -> goal.removeMilestone(goal.indexOfMilestone(milestone.getId())));
        return milestone;
    }

    public void renameMilestone(int goalId, int milestoneId, String title) throws IOException {
        Milestone milestone = requireMilestone(requireGoal(goalId), milestoneId);
        String clean = Validator.validateMilestoneTitle(title);
        String old = milestone.getTitle();
        milestone.setTitle(clean);
        saveGoals(() -> milestone.setTitle(old));
    }

    public void removeMilestone(int goalId, int milestoneId) throws IOException {
        Goal goal = requireGoal(goalId);
        int index = goal.indexOfMilestone(milestoneId);
        requireMilestone(goal, milestoneId);
        Milestone removed = goal.removeMilestone(index);
        saveGoals(() -> goal.insertMilestone(index, removed));
    }

    /**
     * Moves a milestone one step up (-1) or down (+1).
     *
     * @return the milestone's new position
     */
    public int moveMilestone(int goalId, int milestoneId, int direction) throws IOException {
        Goal goal = requireGoal(goalId);
        int from = goal.indexOfMilestone(milestoneId);
        requireMilestone(goal, milestoneId);
        int to = from + (direction < 0 ? -1 : 1);
        if (to < 0 || to >= goal.getMilestoneCount()) {
            return from; // already first or last
        }
        goal.moveMilestone(from, to);
        saveGoals(() -> goal.moveMilestone(to, from));
        return to;
    }

    public void setMilestoneCompleted(int goalId, int milestoneId, boolean completed) throws IOException {
        Milestone milestone = requireMilestone(requireGoal(goalId), milestoneId);
        if (milestone.isCompleted() == completed) {
            return;
        }
        milestone.setCompleted(completed);
        saveGoals(() -> milestone.setCompleted(!completed));
    }

    // ================================================================ helpers

    private Goal requireGoal(int id) {
        Goal goal = workspace.findGoal(id);
        if (goal == null) {
            throw new IllegalArgumentException("This goal no longer exists.");
        }
        return goal;
    }

    private Milestone requireMilestone(Goal goal, int milestoneId) {
        Milestone milestone = goal.findMilestone(milestoneId);
        if (milestone == null) {
            throw new IllegalArgumentException("This milestone no longer exists.");
        }
        return milestone;
    }

    private void saveGoals(Runnable rollback) throws IOException {
        try {
            fileHandler.saveGoals(workspace);
        } catch (IOException | AuthorizationException e) {
            rollback.run();
            throw e;
        }
        workspace.fireDataChanged();
    }
}
