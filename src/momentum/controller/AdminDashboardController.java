package momentum.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Queue;

import momentum.model.AccountSummary;
import momentum.model.ActivityRecord;
import momentum.model.AdminStats;
import momentum.model.Category;
import momentum.model.CategoryStat;
import momentum.model.ChartPoint;
import momentum.model.DashboardStats;
import momentum.model.RecentActivityQueue;
import momentum.model.Workspace;
import momentum.util.DateUtil;
import momentum.util.SortUtil;

/**
 * Calculates the Admin Console's Overview from the stored records each time it is asked.
 * The figures of each account come from {@link DashboardController}, the class behind the
 * user's own Dashboard, and are then added up. The administrator's totals are therefore
 * always the sum of what the users see themselves.
 */
public class AdminDashboardController {

    /** How many recent records and accounts the Overview lists. */
    public static final int RECENT = RecentActivityQueue.CAPACITY;

    private final AdminData data;
    private final UserManagementController users;
    private final Clock clock;

    public AdminDashboardController(AdminData data, UserManagementController users, Clock clock) {
        this.data = data;
        this.users = users;
        this.clock = clock;
    }

    public AdminStats getStats() {
        LocalDate today = LocalDate.now(clock);
        int total = 0;
        int completed = 0;
        int inProgress = 0;
        int planned = 0;
        int completedMinutes = 0;
        int weekMinutes = 0;
        int monthMinutes = 0;
        // an empty account supplies the weeks and months, so the charts have labels without any user
        DashboardStats empty = new DashboardController(new Workspace(null), clock).getDashboardStats();
        List<ChartPoint> weekly = empty.weeklySeries();
        List<ChartPoint> monthly = empty.monthlySeries();
        Map<String, CategoryStat> categories = new HashMap<>(); // normalised name -> totals of all accounts

        for (String owner : data.getOwners()) {
            DashboardStats stats = new DashboardController(data.getWorkspace(owner), clock).getDashboardStats();
            total += stats.totalActivities();
            completed += stats.completedCount();
            inProgress += stats.inProgressCount();
            planned += stats.plannedCount();
            completedMinutes += stats.completedMinutes();
            weekMinutes += stats.weekMinutes();
            monthMinutes += stats.monthMinutes();
            weekly = add(weekly, stats.weeklySeries());
            monthly = add(monthly, stats.monthlySeries());
            for (CategoryStat category : stats.categoryStats()) {
                categories.merge(Category.normalize(category.name()), category, AdminDashboardController::add);
            }
        }

        int userCount = 0;
        int activeUsers = 0;
        int adminCount = 0;
        for (AccountSummary account : users.getAccounts()) {
            if (account.isAdmin()) {
                adminCount++;
            } else {
                userCount++;
                if (account.active()) {
                    activeUsers++;
                }
            }
        }
        return new AdminStats(userCount, activeUsers, adminCount, total, completed, inProgress, planned,
                total == 0 ? 0.0 : completed * 100.0 / total, completedMinutes, weekMinutes, monthMinutes,
                DateUtil.startOfWeek(today), DateUtil.startOfMonth(today), weekly, monthly, rank(categories),
                recentRecords(), recentUsers());
    }

    /** Adds two chart series bar by bar; both cover the same weeks or months. */
    private static List<ChartPoint> add(List<ChartPoint> sum, List<ChartPoint> more) {
        List<ChartPoint> result = new ArrayList<>();
        for (int i = 0; i < sum.size(); i++) {
            ChartPoint point = sum.get(i);
            result.add(new ChartPoint(point.label(), point.detail(), point.minutes() + more.get(i).minutes(),
                    point.current()));
        }
        return result;
    }

    /** The same category name in two accounts counts as one category here (id 0: it has no single owner). */
    private static CategoryStat add(CategoryStat a, CategoryStat b) {
        return new CategoryStat(0, a.name(), a.activityCount() + b.activityCount(),
                a.completedMinutes() + b.completedMinutes());
    }

    /** Most records first; equal counts in alphabetical order, because merge sort is stable. */
    private static List<CategoryStat> rank(Map<String, CategoryStat> categories) {
        List<CategoryStat> byName = SortUtil.mergeSort(new ArrayList<>(categories.values()),
                (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
        return SortUtil.mergeSort(byName, (a, b) -> Integer.compare(b.activityCount(), a.activityCount()));
    }

    /**
     * The most recently added records of all accounts. They pass through a first-in-first-out
     * Queue in the order they were added; when a sixth arrives the oldest leaves, so the newest
     * five remain. (RecentActivityQueue does the same for one account.)
     */
    private List<ActivityRecord> recentRecords() {
        Queue<ActivityRecord> queue = new ArrayDeque<>();
        for (ActivityRecord record : SortUtil.mergeSort(data.getAllRecords(),
                Comparator.comparing(ActivityRecord::activity, SortUtil.BY_CREATED))) {
            queue.offer(record);
            if (queue.size() > RECENT) {
                queue.poll();
            }
        }
        List<ActivityRecord> newestFirst = new ArrayList<>();
        for (ActivityRecord record : queue) {
            newestFirst.add(0, record);
        }
        return newestFirst;
    }

    private List<AccountSummary> recentUsers() {
        List<AccountSummary> recent = new ArrayList<>();
        for (AccountSummary account : users.findAccounts("", UserManagementController.AccountSort.CREATED, false)) {
            if (!account.isAdmin() && recent.size() < RECENT) {
                recent.add(account);
            }
        }
        return recent;
    }
}
