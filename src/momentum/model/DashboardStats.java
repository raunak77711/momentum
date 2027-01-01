package momentum.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Every figure shown on the admin dashboard, calculated in one pass by
 * DashboardController from the stored records. Nothing here is hard-coded.
 *
 * @param totalActivities     number of activity records
 * @param completedCount      activities with status Completed
 * @param inProgressCount     activities with status In Progress
 * @param plannedCount        activities with status Planned
 * @param highPriorityCount   activities with priority High (any status)
 * @param mediumPriorityCount activities with priority Medium (any status)
 * @param lowPriorityCount    activities with priority Low (any status)
 * @param completedMinutes    total minutes of all completed activities
 * @param weekMinutes         completed minutes dated Monday-Sunday of the current week
 * @param monthMinutes        completed minutes dated in the current calendar month
 * @param completionRate      completed / total * 100 (0 when there are no records)
 * @param weekStart           Monday of the current week
 * @param weekEnd             Sunday of the current week
 * @param monthStart          first day of the current month
 * @param monthEnd            last day of the current month
 * @param categoryStats       per-category counts, largest first
 * @param categoryTimeStats   categories that have completed time, most completed minutes first
 * @param recentActivities    the five most recently added activities, newest first (from the Queue)
 * @param activeGoals         goals that are not completed
 * @param completedGoals      goals whose milestones are all done
 * @param goalProgress        progress of every goal
 * @param dailySeries         completed minutes for each of the last 7 days
 * @param weeklySeries        completed minutes for each of the last 8 weeks
 * @param monthlySeries       completed minutes for each of the last 6 months
 */
public record DashboardStats(
        int totalActivities,
        int completedCount,
        int inProgressCount,
        int plannedCount,
        int highPriorityCount,
        int mediumPriorityCount,
        int lowPriorityCount,
        int completedMinutes,
        int weekMinutes,
        int monthMinutes,
        double completionRate,
        LocalDate weekStart,
        LocalDate weekEnd,
        LocalDate monthStart,
        LocalDate monthEnd,
        List<CategoryStat> categoryStats,
        List<CategoryStat> categoryTimeStats,
        List<Activity> recentActivities,
        int activeGoals,
        int completedGoals,
        List<GoalProgress> goalProgress,
        List<ChartPoint> dailySeries,
        List<ChartPoint> weeklySeries,
        List<ChartPoint> monthlySeries) {

    /** Pending = Planned + In Progress. */
    public int pendingCount() {
        return inProgressCount + plannedCount;
    }
}
