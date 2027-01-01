package momentum.model;

import java.time.LocalDate;

/**
 * Progress summary of one goal for the dashboard and home screen.
 *
 * @param goalId         the goal's id
 * @param title          goal title
 * @param percent        0-100, calculated from completed milestones
 * @param doneMilestones completed milestones
 * @param totalMilestones all milestones
 * @param targetDate     target date of the goal
 * @param completed      true when every milestone is done
 */
public record GoalProgress(int goalId, String title, int percent, int doneMilestones,
                           int totalMilestones, LocalDate targetDate, boolean completed) {

    public static GoalProgress of(Goal goal) {
        return new GoalProgress(goal.getId(), goal.getTitle(), goal.getProgressPercent(),
                goal.countCompletedMilestones(), goal.getMilestoneCount(),
                goal.getTargetDate(), goal.isCompleted());
    }
}
