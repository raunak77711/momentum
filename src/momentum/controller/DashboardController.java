package momentum.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import momentum.model.Activity;
import momentum.model.ActivityHeatmap;
import momentum.model.Category;
import momentum.model.CategoryStat;
import momentum.model.ChartPoint;
import momentum.model.DashboardStats;
import momentum.model.Goal;
import momentum.model.GoalProgress;
import momentum.model.HeatmapDay;
import momentum.model.HomeSummary;
import momentum.model.Workspace;
import momentum.util.DateUtil;
import momentum.util.SortUtil;

/**
 * Calculates the dashboard and home-screen figures from the stored records each time
 * they are requested, so they are always up to date after any change or undo.
 * <p>
 * "Productive time" means the duration of <em>completed</em> activities. The week is
 * Monday to Sunday containing today; the month is the current calendar month.
 * All percentages return 0 when there is nothing to divide by.
 */
public class DashboardController {

    private static final DateTimeFormatter DAY_LABEL = DateTimeFormatter.ofPattern("EEE", Locale.ENGLISH);
    private static final DateTimeFormatter DAY_DETAIL = DateTimeFormatter.ofPattern("EEEE d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter WEEK_LABEL = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_LABEL = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH_DETAIL = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);
    private static final Comparator<CategoryStat> CATEGORY_BY_NAME =
            (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name());

    private final Workspace workspace;
    private final Clock clock;

    public DashboardController(Workspace workspace, Clock clock) {
        this.workspace = workspace;
        this.clock = clock;
    }

    public LocalDate today() {
        return LocalDate.now(clock);
    }

    public DashboardStats getDashboardStats() {
        LocalDate today = today();
        LocalDate weekStart = DateUtil.startOfWeek(today);
        LocalDate weekEnd = DateUtil.endOfWeek(today);
        LocalDate monthStart = DateUtil.startOfMonth(today);
        LocalDate monthEnd = DateUtil.endOfMonth(today);

        int completed = 0;
        int inProgress = 0;
        int planned = 0;
        int high = 0;
        int medium = 0;
        int low = 0;
        int completedMinutes = 0;
        int weekMinutes = 0;
        int monthMinutes = 0;
        Map<Integer, int[]> perCategory = new HashMap<>();      // categoryId -> {count, completed minutes}
        Map<LocalDate, Integer> minutesPerDay = new HashMap<>(); // completed minutes by date

        // one traversal of the ArrayList collects every total
        for (Activity activity : workspace.getActivities()) {
            int[] category = perCategory.computeIfAbsent(activity.getCategoryId(), id -> new int[2]);
            category[0]++;
            switch (activity.getPriority()) {
                case HIGH:
                    high++;
                    break;
                case MEDIUM:
                    medium++;
                    break;
                case LOW:
                default:
                    low++;
            }
            switch (activity.getStatus()) {
                case COMPLETED:
                    completed++;
                    int minutes = activity.getDurationMinutes();
                    completedMinutes += minutes;
                    category[1] += minutes;
                    minutesPerDay.merge(activity.getDate(), minutes, Integer::sum);
                    if (DateUtil.isWithin(activity.getDate(), weekStart, weekEnd)) {
                        weekMinutes += minutes;
                    }
                    if (DateUtil.isWithin(activity.getDate(), monthStart, monthEnd)) {
                        monthMinutes += minutes;
                    }
                    break;
                case IN_PROGRESS:
                    inProgress++;
                    break;
                case PLANNED:
                default:
                    planned++;
            }
        }
        int total = workspace.getActivityCount();
        double completionRate = total == 0 ? 0.0 : completed * 100.0 / total;

        List<CategoryStat> categoryStats = new ArrayList<>();
        for (Category category : workspace.getCategories()) {
            int[] values = perCategory.getOrDefault(category.getId(), new int[2]);
            categoryStats.add(new CategoryStat(category.getId(), category.getName(), values[0], values[1]));
        }
        // largest first; equal counts keep alphabetical order because merge sort is stable
        categoryStats = SortUtil.mergeSort(SortUtil.mergeSort(categoryStats, CATEGORY_BY_NAME),
                (a, b) -> Integer.compare(b.activityCount(), a.activityCount()));

        // the time-by-category donut: only categories with completed time, most minutes first
        // (equal minutes again keep alphabetical order)
        List<CategoryStat> categoryTimeStats = new ArrayList<>();
        for (CategoryStat stat : categoryStats) {
            if (stat.completedMinutes() > 0) {
                categoryTimeStats.add(stat);
            }
        }
        categoryTimeStats = SortUtil.mergeSort(SortUtil.mergeSort(categoryTimeStats, CATEGORY_BY_NAME),
                (a, b) -> Integer.compare(b.completedMinutes(), a.completedMinutes()));

        int activeGoals = 0;
        int completedGoals = 0;
        List<GoalProgress> goals = new ArrayList<>();
        for (Goal goal : workspace.getGoals()) {
            if (goal.isCompleted()) {
                completedGoals++;
            } else {
                activeGoals++;
            }
            goals.add(GoalProgress.of(goal));
        }
        goals = sortGoals(goals);

        return new DashboardStats(total, completed, inProgress, planned, high, medium, low, completedMinutes,
                weekMinutes, monthMinutes, completionRate, weekStart, weekEnd, monthStart, monthEnd, categoryStats,
                categoryTimeStats, workspace.getRecentActivities().newestFirst(), activeGoals, completedGoals, goals,
                dailySeries(today, minutesPerDay), weeklySeries(today, minutesPerDay),
                monthlySeries(today, minutesPerDay));
    }

    public HomeSummary getHomeSummary() {
        LocalDate today = today();
        LocalDate weekStart = DateUtil.startOfWeek(today);
        LocalDate weekEnd = DateUtil.endOfWeek(today);
        List<Activity> todays = new ArrayList<>();
        int done = 0;
        int doneMinutes = 0;
        int weekMinutes = 0;
        for (Activity activity : workspace.getActivities()) {
            if (activity.getDate().equals(today)) {
                todays.add(activity);
                if (activity.isCompleted()) {
                    done++;
                    doneMinutes += activity.getDurationMinutes();
                }
            }
            if (activity.isCompleted() && DateUtil.isWithin(activity.getDate(), weekStart, weekEnd)) {
                weekMinutes += activity.getDurationMinutes();
            }
        }
        // pending first (Planned/In Progress), then completed; same status keeps priority order High -> Low
        todays = SortUtil.mergeSort(SortUtil.mergeSort(todays, SortUtil.BY_PRIORITY.reversed()),
                (a, b) -> Boolean.compare(a.isCompleted(), b.isCompleted()));
        int percent = todays.isEmpty() ? 0 : (int) Math.round(done * 100.0 / todays.size());

        List<GoalProgress> active = new ArrayList<>();
        for (GoalProgress goal : sortGoals(goalProgressList())) {
            if (!goal.completed()) {
                active.add(goal);
            }
        }
        return new HomeSummary(workspace.getUser().getFirstName(), today, todays, done, todays.size() - done,
                percent, doneMinutes, weekMinutes, workspace.getRecentActivities().newestFirst(), active,
                workspace.getActivityCount());
    }

    /** "Good morning", "Good afternoon" or "Good evening" for the current time. */
    public String greeting() {
        return DateUtil.greeting(LocalTime.now(clock));
    }

    // ================================================================ activity heatmap

    /**
     * Completed activities per day for this week and the 52 weeks before it (Monday to
     * Sunday weeks, as everywhere else in Momentum), plus the active-day totals and streaks.
     * Only completed activities count; days after today are not part of the result.
     */
    public ActivityHeatmap getActivityHeatmap() {
        LocalDate today = today();
        LocalDate firstDay = DateUtil.startOfWeek(today).minusWeeks(ActivityHeatmap.WEEKS - 1);

        // one traversal of the ArrayList groups the completed activities by date
        Map<LocalDate, int[]> perDay = new HashMap<>();   // date -> {completed count, completed minutes}
        int busiest = 0;
        for (Activity activity : workspace.getActivities()) {
            if (activity.isCompleted() && DateUtil.isWithin(activity.getDate(), firstDay, today)) {
                int[] day = perDay.computeIfAbsent(activity.getDate(), date -> new int[2]);
                day[0]++;
                day[1] += activity.getDurationMinutes();
                busiest = Math.max(busiest, day[0]);
            }
        }
        int scale = ActivityHeatmap.scaleFor(busiest);

        // one pass over the days, oldest first, builds the squares and the longest streak
        List<HeatmapDay> days = new ArrayList<>();
        int total = 0;
        int activeDays = 0;
        int run = 0;
        int longest = 0;
        for (LocalDate date = firstDay; !date.isAfter(today); date = date.plusDays(1)) {
            int[] values = perDay.getOrDefault(date, new int[2]);
            days.add(new HeatmapDay(date, values[0], values[1], ActivityHeatmap.levelFor(values[0], scale)));
            total += values[0];
            if (values[0] > 0) {
                activeDays++;
                run++;
                longest = Math.max(longest, run);
            } else {
                run = 0;
            }
        }
        return new ActivityHeatmap(firstDay, today, days, total, activeDays, currentStreak(days), longest, busiest);
    }

    /**
     * Counts active days backwards from the last day (today). Today is skipped when nothing
     * has been completed yet, because the day is not over: a streak that reached yesterday
     * is still current until today ends.
     */
    static int currentStreak(List<HeatmapDay> days) {
        int index = days.size() - 1;
        if (index >= 0 && days.get(index).completedCount() == 0) {
            index--;
        }
        int streak = 0;
        while (index >= 0 && days.get(index).completedCount() > 0) {
            streak++;
            index--;
        }
        return streak;
    }

    // ================================================================ chart series

    private List<ChartPoint> dailySeries(LocalDate today, Map<LocalDate, Integer> minutesPerDay) {
        List<ChartPoint> points = new ArrayList<>();
        for (int back = 6; back >= 0; back--) {
            LocalDate day = today.minusDays(back);
            points.add(new ChartPoint(day.format(DAY_LABEL), day.format(DAY_DETAIL),
                    minutesPerDay.getOrDefault(day, 0), back == 0));
        }
        return points;
    }

    private List<ChartPoint> weeklySeries(LocalDate today, Map<LocalDate, Integer> minutesPerDay) {
        List<ChartPoint> points = new ArrayList<>();
        LocalDate thisWeek = DateUtil.startOfWeek(today);
        for (int back = 7; back >= 0; back--) {
            LocalDate start = thisWeek.minusWeeks(back);
            int minutes = 0;
            for (int day = 0; day < 7; day++) {
                minutes += minutesPerDay.getOrDefault(start.plusDays(day), 0);
            }
            points.add(new ChartPoint(start.format(WEEK_LABEL),
                    "Week of " + start.format(DateUtil.SHORT) + " (Mon\u2013Sun)", minutes, back == 0));
        }
        return points;
    }

    private List<ChartPoint> monthlySeries(LocalDate today, Map<LocalDate, Integer> minutesPerDay) {
        List<ChartPoint> points = new ArrayList<>();
        YearMonth thisMonth = YearMonth.from(today);
        for (int back = 5; back >= 0; back--) {
            YearMonth month = thisMonth.minusMonths(back);
            int minutes = 0;
            for (Map.Entry<LocalDate, Integer> entry : minutesPerDay.entrySet()) {
                if (YearMonth.from(entry.getKey()).equals(month)) {
                    minutes += entry.getValue();
                }
            }
            points.add(new ChartPoint(month.format(MONTH_LABEL), month.format(MONTH_DETAIL), minutes, back == 0));
        }
        return points;
    }

    // ================================================================ helpers

    private List<GoalProgress> goalProgressList() {
        List<GoalProgress> goals = new ArrayList<>();
        for (Goal goal : workspace.getGoals()) {
            goals.add(GoalProgress.of(goal));
        }
        return goals;
    }

    /** Active goals first, each group ordered by nearest target date. */
    private static List<GoalProgress> sortGoals(List<GoalProgress> goals) {
        List<GoalProgress> byDate = SortUtil.mergeSort(goals, (a, b) -> a.targetDate().compareTo(b.targetDate()));
        return SortUtil.mergeSort(byDate, (a, b) -> Boolean.compare(a.completed(), b.completed()));
    }
}
