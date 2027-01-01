package momentum.controller;

import static momentum.controller.ControllerTestSupport.CLOCK;
import static momentum.controller.ControllerTestSupport.TODAY;
import static momentum.controller.ControllerTestSupport.form;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.ActivityHeatmap;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.CategoryStat;
import momentum.model.DashboardStats;
import momentum.model.HeatmapDay;
import momentum.model.HomeSummary;
import momentum.model.Priority;
import momentum.model.Workspace;
import momentum.util.FileHandler;

class DashboardControllerTest {

    @TempDir
    Path dataDir;

    private Workspace ws;
    private ActivityController activities;
    private DashboardController dashboard;
    private int academics;
    private int fitness;

    @BeforeEach
    void setUp() {
        ws = ControllerTestSupport.workspace("dana");
        activities = new ActivityController(ws, new FileHandler(dataDir), CLOCK);
        dashboard = new DashboardController(ws, CLOCK);
        academics = ws.getCategories().get(0).getId();
        fitness = ws.getCategories().get(1).getId();
    }

    @Test
    @DisplayName("TC-DASH-01 Empty data set: all figures are zero, no division by zero")
    @TestSpec(input = "No activities",
            expected = "All figures 0, rate 0.0, chart series of 7/8/6 points, home 0%")
    void emptyData() {
        DashboardStats stats = dashboard.getDashboardStats();
        assertEquals(0, stats.totalActivities());
        assertEquals(0.0, stats.completionRate());
        assertEquals(7, stats.dailySeries().size());
        assertEquals(8, stats.weeklySeries().size());
        assertEquals(6, stats.monthlySeries().size());
        HomeSummary home = dashboard.getHomeSummary();
        assertEquals(0, home.todayCompletionPercent());
        assertTrue(home.todayActivities().isEmpty());
    }

    @Test
    @DisplayName("TC-DASH-02 Counts, completion rate and total completed time")
    @TestSpec(input = "4 activities: 2 completed (30 + 60 min), 1 in progress, 1 planned",
            expected = "Total 4, completed 2, pending 2, in progress 1, rate 50.0%, 90 min")
    void counts() throws IOException {
        activities.createActivity(form("A", academics, TODAY, 30, ActivityStatus.COMPLETED));
        activities.createActivity(form("B", academics, TODAY, 45, ActivityStatus.IN_PROGRESS));
        activities.createActivity(form("C", fitness, TODAY.minusDays(40), 60, ActivityStatus.COMPLETED));
        activities.createActivity(form("D", fitness, TODAY.plusDays(2), 15, ActivityStatus.PLANNED));
        DashboardStats stats = dashboard.getDashboardStats();
        assertEquals(4, stats.totalActivities());
        assertEquals(2, stats.completedCount());
        assertEquals(2, stats.pendingCount());
        assertEquals(1, stats.inProgressCount());
        assertEquals(50.0, stats.completionRate());
        assertEquals(90, stats.completedMinutes());
    }

    @Test
    @DisplayName("TC-DASH-03 Weekly (Mon-Sun) and monthly totals include only completed time in range")
    @TestSpec(input = "Completed on 21 Dec, 20 Dec, 1 Dec and 30 Nov; planned on 22 Dec (today Tue 22 Dec 2026)",
            expected = "Week 21-27 Dec = 10 min; month = 70 min; chart bars 10/20 (weeks) and 70/80 (months)")
    void weekAndMonth() throws IOException {
        // TODAY is Tuesday 22 Dec 2026: the week is Mon 21 - Sun 27 Dec, the month is 1 - 31 Dec
        activities.createActivity(form("Mon", academics, LocalDate.of(2026, 12, 21), 10, ActivityStatus.COMPLETED));
        activities.createActivity(form("Sun before", academics, LocalDate.of(2026, 12, 20), 20, ActivityStatus.COMPLETED));
        activities.createActivity(form("Dec 1", academics, LocalDate.of(2026, 12, 1), 40, ActivityStatus.COMPLETED));
        activities.createActivity(form("Nov 30", academics, LocalDate.of(2026, 11, 30), 80, ActivityStatus.COMPLETED));
        activities.createActivity(form("Planned", academics, LocalDate.of(2026, 12, 22), 160, ActivityStatus.PLANNED));
        DashboardStats stats = dashboard.getDashboardStats();
        assertEquals(LocalDate.of(2026, 12, 21), stats.weekStart());
        assertEquals(LocalDate.of(2026, 12, 27), stats.weekEnd());
        assertEquals(10, stats.weekMinutes());
        assertEquals(70, stats.monthMinutes());
        assertEquals(10, stats.weeklySeries().get(7).minutes());   // current week bar
        assertEquals(20, stats.weeklySeries().get(6).minutes());   // previous week bar
        assertEquals(70, stats.monthlySeries().get(5).minutes());  // December
        assertEquals(80, stats.monthlySeries().get(4).minutes());  // November
    }

    @Test
    @DisplayName("TC-DASH-04 Category distribution is ordered largest first")
    @TestSpec(input = "2 Fitness activities, 1 Academics",
            expected = "Fitness first, with 2")
    void categories() throws IOException {
        activities.createActivity(form("A", fitness, TODAY, 10, ActivityStatus.PLANNED));
        activities.createActivity(form("B", fitness, TODAY, 10, ActivityStatus.PLANNED));
        activities.createActivity(form("C", academics, TODAY, 10, ActivityStatus.PLANNED));
        DashboardStats stats = dashboard.getDashboardStats();
        assertEquals("Fitness", stats.categoryStats().get(0).name());
        assertEquals(2, stats.categoryStats().get(0).activityCount());
    }

    @Test
    @DisplayName("TC-DASH-05 Statistics update immediately after an undo")
    @TestSpec(input = "Create a completed activity, then undo",
            expected = "Completed 1, then 0; recent list empty")
    void updatesAfterUndo() throws IOException {
        activities.createActivity(form("A", fitness, TODAY, 25, ActivityStatus.COMPLETED));
        assertEquals(1, dashboard.getDashboardStats().completedCount());
        activities.undo();
        assertEquals(0, dashboard.getDashboardStats().completedCount());
        assertEquals(0, dashboard.getDashboardStats().recentActivities().size());
    }

    @Test
    @DisplayName("TC-DASH-06 Home summary: today's completion percentage")
    @TestSpec(input = "3 activities today (1 completed), 1 completed yesterday",
            expected = "3 today, 1 completed, 2 pending, 33%, week 50 min")
    void homeSummary() throws IOException {
        activities.createActivity(form("A", fitness, TODAY, 25, ActivityStatus.COMPLETED));
        activities.createActivity(form("B", fitness, TODAY, 25, ActivityStatus.PLANNED));
        activities.createActivity(form("C", fitness, TODAY, 25, ActivityStatus.IN_PROGRESS));
        activities.createActivity(form("Yesterday", fitness, TODAY.minusDays(1), 25, ActivityStatus.COMPLETED));
        HomeSummary home = dashboard.getHomeSummary();
        assertEquals(3, home.todayActivities().size());
        assertEquals(1, home.todayCompleted());
        assertEquals(2, home.todayPending());
        assertEquals(33, home.todayCompletionPercent());
        assertEquals(50, home.weekMinutes());
    }

    // ================================================================ activity heatmap

    @Test
    @DisplayName("TC-DASH-07 Heatmap covers this week and the 52 before it, Monday to today")
    @TestSpec(input = "No activities; today Tuesday 22 Dec 2026",
            expected = "366 days from Monday 22 Dec 2025 to 22 Dec 2026 in 53 week columns; all levels 0; "
                    + "totals and streaks 0")
    void heatmapPeriod() {
        ActivityHeatmap heatmap = dashboard.getActivityHeatmap();
        assertEquals(LocalDate.of(2025, 12, 22), heatmap.firstDay());
        assertEquals(DayOfWeek.MONDAY, heatmap.firstDay().getDayOfWeek());
        assertEquals(TODAY, heatmap.today());
        assertEquals(366, heatmap.days().size());
        assertEquals(53, heatmap.weekCount());
        assertEquals(heatmap.firstDay(), heatmap.days().get(0).date());
        assertEquals(TODAY, heatmap.days().get(365).date());
        for (HeatmapDay day : heatmap.days()) {
            assertEquals(0, day.level());
        }
        assertEquals(0, heatmap.totalCompleted());
        assertEquals(0, heatmap.activeDays());
        assertEquals(0, heatmap.currentStreak());
        assertEquals(0, heatmap.longestStreak());
    }

    @Test
    @DisplayName("TC-DASH-08 Heatmap counts only completed activities inside the period")
    @TestSpec(input = "Today: 2 completed (30 + 15 min) and 1 planned; 1 completed on 22 Dec 2025 (first day); "
            + "1 completed on 21 Dec 2025 (day before)",
            expected = "Today's square 2 activities, 45 min; first square 1; total 3 on 2 active days")
    void heatmapCounts() throws IOException {
        activities.createActivity(form("Today A", academics, TODAY, 30, ActivityStatus.COMPLETED));
        activities.createActivity(form("Today B", fitness, TODAY, 15, ActivityStatus.COMPLETED));
        activities.createActivity(form("Today planned", fitness, TODAY, 60, ActivityStatus.PLANNED));
        activities.createActivity(form("First day", academics, LocalDate.of(2025, 12, 22), 20, ActivityStatus.COMPLETED));
        activities.createActivity(form("Too old", academics, LocalDate.of(2025, 12, 21), 20, ActivityStatus.COMPLETED));
        ActivityHeatmap heatmap = dashboard.getActivityHeatmap();
        HeatmapDay today = heatmap.days().get(heatmap.days().size() - 1);
        assertEquals(2, today.completedCount());
        assertEquals(45, today.completedMinutes());
        assertEquals(1, heatmap.days().get(0).completedCount());
        assertEquals(3, heatmap.totalCompleted());
        assertEquals(2, heatmap.activeDays());
        assertEquals(2, heatmap.busiestCount());
    }

    @Test
    @DisplayName("TC-DASH-09 Heatmap shades are quarters of the busiest day, at least one activity apart")
    @TestSpec(input = "Busiest days of 2 and of 8 completed activities; counts 0-8",
            expected = "Busiest 2 (scale 4): 1 -> level 1, 2 -> level 2. Busiest 8: 1-2 -> 1, 3-4 -> 2, 5-6 -> 3, "
                    + "7-8 -> 4; legend ranges match")
    void heatmapLevels() throws IOException {
        // through the controller: a busiest day of 2 keeps one activity per shade
        activities.createActivity(form("One", academics, TODAY.minusDays(3), 10, ActivityStatus.COMPLETED));
        activities.createActivity(form("Two A", academics, TODAY.minusDays(1), 10, ActivityStatus.COMPLETED));
        activities.createActivity(form("Two B", academics, TODAY.minusDays(1), 10, ActivityStatus.COMPLETED));
        ActivityHeatmap heatmap = dashboard.getActivityHeatmap();
        int last = heatmap.days().size() - 1;
        assertEquals(4, heatmap.scale());
        assertEquals(1, heatmap.days().get(last - 3).level());
        assertEquals(2, heatmap.days().get(last - 1).level());
        assertEquals(0, heatmap.days().get(last).level());

        // the rule itself, for a busiest day of 8
        int[] expected = {0, 1, 1, 2, 2, 3, 3, 4, 4};
        for (int count = 0; count <= 8; count++) {
            assertEquals(expected[count], ActivityHeatmap.levelFor(count, ActivityHeatmap.scaleFor(8)), "count " + count);
        }
        ActivityHeatmap busy = new ActivityHeatmap(TODAY, TODAY, List.of(), 0, 0, 0, 0, 10);
        for (int count = 1; count <= 10; count++) {
            int level = ActivityHeatmap.levelFor(count, busy.scale());
            assertTrue(busy.lowestCount(level) <= count && count <= busy.highestCount(level), "legend for " + count);
        }
    }

    @Test
    @DisplayName("TC-DASH-10 Current streak counts back from today, or from yesterday until today has a completion")
    @TestSpec(input = "Completed on 21, 20 and 19 Dec, none on 18 Dec, completed on 17 Dec; then one more today",
            expected = "Current streak 3 (today not over yet); after completing one today: 4")
    void heatmapCurrentStreak() throws IOException {
        for (int back = 1; back <= 3; back++) {
            activities.createActivity(form("Day -" + back, fitness, TODAY.minusDays(back), 20, ActivityStatus.COMPLETED));
        }
        activities.createActivity(form("Day -5", fitness, TODAY.minusDays(5), 20, ActivityStatus.COMPLETED));
        assertEquals(3, dashboard.getActivityHeatmap().currentStreak());
        activities.createActivity(form("Today", fitness, TODAY, 20, ActivityStatus.COMPLETED));
        assertEquals(4, dashboard.getActivityHeatmap().currentStreak());
    }

    @Test
    @DisplayName("TC-DASH-11 Longest streak and a broken current streak")
    @TestSpec(input = "Completed on 5 days in a row (2-6 Nov 2026) and on 20 Dec 2026 only",
            expected = "Longest streak 5; current streak 0 (no completion today or yesterday); 6 active days")
    void heatmapLongestStreak() throws IOException {
        for (int day = 2; day <= 6; day++) {
            activities.createActivity(form("Nov " + day, academics, LocalDate.of(2026, 11, day), 30,
                    ActivityStatus.COMPLETED));
        }
        activities.createActivity(form("Dec 20", academics, LocalDate.of(2026, 12, 20), 30, ActivityStatus.COMPLETED));
        ActivityHeatmap heatmap = dashboard.getActivityHeatmap();
        assertEquals(5, heatmap.longestStreak());
        assertEquals(0, heatmap.currentStreak());
        assertEquals(6, heatmap.activeDays());
    }

    @Test
    @DisplayName("TC-DASH-12 Priority counts for the priority donut include every status")
    @TestSpec(input = "2 High (1 completed, 1 planned), 1 Medium in progress, 3 Low (2 completed, 1 planned)",
            expected = "High 2, Medium 1, Low 3; the three add up to the 6 activities")
    void priorityCounts() throws IOException {
        activities.createActivity(withPriority("H1", Priority.HIGH, ActivityStatus.COMPLETED));
        activities.createActivity(withPriority("H2", Priority.HIGH, ActivityStatus.PLANNED));
        activities.createActivity(withPriority("M1", Priority.MEDIUM, ActivityStatus.IN_PROGRESS));
        activities.createActivity(withPriority("L1", Priority.LOW, ActivityStatus.COMPLETED));
        activities.createActivity(withPriority("L2", Priority.LOW, ActivityStatus.COMPLETED));
        activities.createActivity(withPriority("L3", Priority.LOW, ActivityStatus.PLANNED));
        DashboardStats stats = dashboard.getDashboardStats();
        assertEquals(2, stats.highPriorityCount());
        assertEquals(1, stats.mediumPriorityCount());
        assertEquals(3, stats.lowPriorityCount());
        assertEquals(stats.totalActivities(),
                stats.highPriorityCount() + stats.mediumPriorityCount() + stats.lowPriorityCount());
    }

    @Test
    @DisplayName("TC-DASH-13 Time by category counts only completed minutes, most time first")
    @TestSpec(input = "Academics: 2 activities, 20 min completed + 1 planned of 300 min; Fitness: 1 completed of 45 min; "
            + "Music: no activities",
            expected = "Fitness (45 min) first, then Academics (20 min); Music and the planned minutes left out")
    void categoryTime() throws IOException {
        ws.addCategory(new Category(ws.takeNextCategoryId(), "Music"));
        activities.createActivity(form("A", academics, TODAY, 20, ActivityStatus.COMPLETED));
        activities.createActivity(form("B", academics, TODAY.plusDays(1), 300, ActivityStatus.PLANNED));
        activities.createActivity(form("C", fitness, TODAY, 45, ActivityStatus.COMPLETED));
        DashboardStats stats = dashboard.getDashboardStats();
        assertEquals("Academics", stats.categoryStats().get(0).name());   // most records
        List<CategoryStat> byTime = stats.categoryTimeStats();
        assertEquals(2, byTime.size());
        assertEquals("Fitness", byTime.get(0).name());
        assertEquals(45, byTime.get(0).completedMinutes());
        assertEquals("Academics", byTime.get(1).name());
        assertEquals(20, byTime.get(1).completedMinutes());
    }

    private ActivityForm withPriority(String title, Priority priority, ActivityStatus status) {
        String date = (status == ActivityStatus.COMPLETED ? TODAY : TODAY.plusDays(1)).toString();
        return new ActivityForm(title, "", academics, date, "30", priority, status, 0);
    }
}
