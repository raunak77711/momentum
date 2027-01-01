package momentum.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Every figure on the Admin Console's Overview, added up by AdminDashboardController from
 * the stored records of all ordinary accounts. Nothing here is hard-coded.
 *
 * @param userCount        registered ordinary accounts
 * @param activeUserCount  how many of them are active
 * @param adminCount       administrator accounts
 * @param totalActivities  activity records of all accounts
 * @param completedCount   records with status Completed
 * @param inProgressCount  records with status In Progress
 * @param plannedCount     records with status Planned
 * @param completionRate   completed / total * 100 (0 when there are no records)
 * @param completedMinutes minutes of all completed activities
 * @param weekMinutes      completed minutes in the current week (Monday-Sunday)
 * @param monthMinutes     completed minutes in the current calendar month
 * @param weekStart        Monday of the current week
 * @param monthStart       first day of the current month
 * @param weeklySeries     completed minutes for each of the last 8 weeks
 * @param monthlySeries    completed minutes for each of the last 6 months
 * @param categoryStats    records per category name across all accounts, most records first
 * @param recentActivities the five most recently added records, newest first (from a Queue)
 * @param recentUsers      the five most recently registered accounts, newest first
 */
public record AdminStats(
        int userCount,
        int activeUserCount,
        int adminCount,
        int totalActivities,
        int completedCount,
        int inProgressCount,
        int plannedCount,
        double completionRate,
        int completedMinutes,
        int weekMinutes,
        int monthMinutes,
        LocalDate weekStart,
        LocalDate monthStart,
        List<ChartPoint> weeklySeries,
        List<ChartPoint> monthlySeries,
        List<CategoryStat> categoryStats,
        List<ActivityRecord> recentActivities,
        List<AccountSummary> recentUsers) {
}
