package momentum.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Figures for the home screen, all calculated from stored records.
 *
 * @param firstName          used in the welcome message
 * @param today              the current date
 * @param todayActivities    activities dated today
 * @param todayCompleted     how many of today's activities are completed
 * @param todayPending       how many of today's activities are not completed yet
 * @param todayCompletionPercent completed / today's total * 100 (0 when nothing is planned)
 * @param todayCompletedMinutes  minutes completed today
 * @param weekMinutes        minutes completed this week (Monday-Sunday)
 * @param recentActivities   five most recently added activities, newest first
 * @param activeGoals        goals that are still in progress
 * @param totalActivities    all activity records
 */
public record HomeSummary(
        String firstName,
        LocalDate today,
        List<Activity> todayActivities,
        int todayCompleted,
        int todayPending,
        int todayCompletionPercent,
        int todayCompletedMinutes,
        int weekMinutes,
        List<Activity> recentActivities,
        List<GoalProgress> activeGoals,
        int totalActivities) {
}
