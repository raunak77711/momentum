package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.ScrollPaneConstants;

import momentum.components.ActivityHeatmapChart;
import momentum.components.BarChart;
import momentum.components.Card;
import momentum.components.DonutChart;
import momentum.components.DonutChart.Slice;
import momentum.components.EmptyStatePanel;
import momentum.components.GoalProgressList;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.RankedBarList;
import momentum.components.ResponsiveLayout;
import momentum.components.SegmentedBar;
import momentum.components.SegmentedBar.Part;
import momentum.components.SegmentedControl;
import momentum.components.StatCard;
import momentum.components.StyledTable;
import momentum.components.Ui;
import momentum.controller.ActivityController;
import momentum.controller.DashboardController;
import momentum.controller.NavigationController;
import momentum.controller.NavigationController.Page;
import momentum.model.Activity;
import momentum.model.ActivityHeatmap;
import momentum.model.CategoryStat;
import momentum.model.ChartPoint;
import momentum.model.DashboardStats;
import momentum.model.Priority;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Admin dashboard. All statistics come from {@link DashboardController#getDashboardStats()},
 * which calculates them from the stored activity and goal records each time the screen
 * refreshes (after every create, update, delete or undo). The activity heatmap comes from
 * {@link DashboardController#getActivityHeatmap()}; clicking a day in it opens that day's
 * completed activities on the Activities page. Two donut charts show how the completed time
 * splits across categories and how the activities split across priorities. The "Recently
 * added" table lets the user view, edit and delete records directly from the dashboard.
 */
public class DashboardView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    /** Time ranges of the productive-time chart. */
    private enum Range {
        DAYS("Days", "Completed time per day \u00B7 last 7 days"),
        WEEKS("Weeks", "Completed time per week (Monday\u2013Sunday) \u00B7 last 8 weeks"),
        MONTHS("Months", "Completed time per calendar month \u00B7 last 6 months");

        private final String label;
        private final String caption;

        Range(String label, String caption) {
            this.label = label;
            this.caption = caption;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private final transient DashboardController dashboard;
    private final transient ActivityController activities;
    private final transient ActivityActions actions;
    private final transient NavigationController navigation;

    private final PageHeader header = new PageHeader("Dashboard", " ");
    private final JButton undoButton = Ui.secondaryButton("Undo", Glyph.UNDO);

    private final StatCard totalCard = new StatCard("Total activities", null);
    private final StatCard completedCard = new StatCard("Completed", Token.SUCCESS);
    private final StatCard pendingCard = new StatCard("Pending", Token.WARNING);
    private final StatCard rateCard = new StatCard("Completion rate", null).withMeter();
    private final StatCard durationCard = new StatCard("Total completed time", null);
    private final StatCard weekCard = new StatCard("This week", null);
    private final StatCard monthCard = new StatCard("This month", null);
    private final StatCard goalsCard = new StatCard("Active goals", null);

    private final ActivityHeatmapChart heatmapChart = new ActivityHeatmapChart();
    private final JLabel heatTotal = heatmapFigure();
    private final JLabel heatActiveDays = heatmapFigure();
    private final JLabel heatCurrentStreak = heatmapFigure();
    private final JLabel heatLongestStreak = heatmapFigure();

    private final SegmentedControl<Range> rangeControl = new SegmentedControl<>(List.of(Range.values()));
    private final BarChart barChart = new BarChart();
    private final JLabel chartCaption = Ui.caption(" ");
    private final SegmentedBar statusBar = new SegmentedBar();
    private final RankedBarList categoryList = new RankedBarList();
    private final DonutChart categoryTimeChart = new DonutChart("No completed time yet.");
    private final DonutChart priorityChart = new DonutChart("No activities yet.");
    private final GoalProgressList goalList;

    private final ActivityTableModel recentModel;
    private final StyledTable recentTable;
    private final CardLayout recentCards = new CardLayout();
    private final JPanel recentHolder = new JPanel(recentCards);
    private final JButton viewButton = Ui.iconButton(Glyph.LIST, "View details");
    private final JButton editButton = Ui.iconButton(Glyph.EDIT, "Edit");
    private final JButton deleteButton = Ui.iconButton(Glyph.TRASH, "Delete");

    private transient DashboardStats stats;

    public DashboardView(DashboardController dashboard, ActivityController activities, ActivityActions actions,
                         NavigationController navigation) {
        super(new BorderLayout());
        this.dashboard = dashboard;
        this.activities = activities;
        this.actions = actions;
        this.navigation = navigation;
        setOpaque(false);

        recentModel = new ActivityTableModel(activities);
        recentTable = recentModel.createTable();
        ActivityTableModel.hideColumn(recentTable, ActivityTableModel.COL_ID);
        ActivityTableModel.hideColumn(recentTable, ActivityTableModel.COL_PRIORITY);

        JButton newGoal = Ui.secondaryButton("Set a goal", Glyph.FLAG);
        newGoal.addActionListener(e -> navigation.navigate(Page.GOALS));
        goalList = new GoalProgressList(4, new EmptyStatePanel(Glyph.FLAG, "No goals yet",
                "Goal progress will appear here.", newGoal));

        undoButton.addActionListener(e -> actions.undo(this));
        JButton newActivity = Ui.primaryButton("New activity", Glyph.PLUS);
        newActivity.setToolTipText("Add an activity (Ctrl+N)");
        newActivity.addActionListener(e -> actions.create(this));
        header.addAction(undoButton);
        header.addAction(newActivity);

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(statTiles(), Ui.GAP_XL);
        page.addSection(heatmapCard(), Ui.GAP_L);
        page.addSection(chartRow(), Ui.GAP_L);
        page.addSection(donutRow(), Ui.GAP_L);
        page.addSection(bottomRow(), 0);
        add(page.inScrollPane(), BorderLayout.CENTER);

        rangeControl.setSelected(Range.DAYS);
        rangeControl.addSelectionListener(range -> showRange());
        heatmapChart.setDayListener(navigation::openCompletedOn);
        installTableActions();
    }

    // ================================================================ layout

    private JComponent statTiles() {
        JPanel grid = new JPanel(ResponsiveLayout.grid(Ui.GAP_L, 180, 4, 2, 1));
        grid.setOpaque(false);
        for (StatCard card : new StatCard[] {totalCard, completedCard, pendingCard, rateCard,
                durationCard, weekCard, monthCard, goalsCard}) {
            grid.add(card);
        }
        return grid;
    }

    private JComponent heatmapCard() {
        JPanel figures = Ui.row(FlowLayout.LEFT, 0,
                heatmapItem(heatTotal, "completed in the last year", null),
                heatmapItem(heatActiveDays, "active days", "Days with at least one completed activity"),
                heatmapItem(heatCurrentStreak, "current streak", "Active days in a row up to today. "
                        + "Until something is completed today, a streak that reached yesterday still counts."),
                heatmapItem(heatLongestStreak, "longest streak", "Most active days in a row in the period shown"));

        JPanel content = Ui.transparent(new BorderLayout(0, Ui.GAP_M));
        content.add(figures, BorderLayout.NORTH);
        content.add(heatmapChart, BorderLayout.CENTER);
        content.add(Ui.caption("Each square is one day. Click a coloured day to open its completed activities."),
                BorderLayout.SOUTH);
        return Card.titled("Activity in the last year", Ui.caption("Completed activities per day"), content);
    }

    private static JLabel heatmapFigure() {
        return Ui.label("0", ThemeManager.semibold(18f), Token.TEXT_PRIMARY);
    }

    /** A figure above the heatmap: the value with its label underneath. */
    private static JComponent heatmapItem(JLabel value, String label, String tooltip) {
        JLabel caption = Ui.muted(label);
        JPanel item = Ui.column(2, value, caption);
        item.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, Ui.GAP_XL + Ui.GAP_S));
        if (tooltip != null) {
            value.setToolTipText(tooltip);
            caption.setToolTipText(tooltip);
        }
        return item;
    }

    private JComponent chartRow() {
        JPanel chartContent = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        chartContent.add(barChart, BorderLayout.CENTER);
        chartContent.add(chartCaption, BorderLayout.SOUTH);
        Card chartCard = Card.titled("Productive time", rangeControl, chartContent);

        Card statusCard = Card.titled("Status distribution", null, statusBar);
        JButton allGoals = Ui.linkButton("All goals");
        allGoals.addActionListener(e -> navigation.navigate(Page.GOALS));
        Card goalsProgress = Card.titled("Goal progress", allGoals, goalList);

        JPanel side = Ui.transparent(new BorderLayout(0, Ui.GAP_L));
        side.add(statusCard, BorderLayout.NORTH);
        side.add(goalsProgress, BorderLayout.CENTER);

        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 900, 2, 1.15));
        row.setOpaque(false);
        row.add(chartCard);
        row.add(side);
        return row;
    }

    /** Two donut charts side by side (stacked when the window is narrow). */
    private JComponent donutRow() {
        Card time = Card.titled("Time by category", Ui.caption("Completed time"), categoryTimeChart);
        Card priority = Card.titled("Activities by priority", Ui.caption("Number of records"), priorityChart);

        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 900, 1, 1));
        row.setOpaque(false);
        row.add(time);
        row.add(priority);
        return row;
    }

    private JComponent bottomRow() {
        Card categories = Card.titled("Activities by category", Ui.caption("Number of records"), categoryList);

        JScrollPane scroll = new JScrollPane(recentTable);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        recentTable.setPreferredScrollableViewportSize(new Dimension(520, recentTable.getRowHeight() * 5));
        recentHolder.setOpaque(false);
        recentHolder.add(scroll, "table");
        JButton add = Ui.secondaryButton("New activity", Glyph.PLUS);
        add.addActionListener(e -> actions.create(this));
        recentHolder.add(new EmptyStatePanel(Glyph.INBOX, "No activities yet",
                "The five most recently added activities appear here.", add), "empty");

        JPanel tools = Ui.row(FlowLayout.RIGHT, 2, viewButton, editButton, deleteButton);
        Card recent = Card.titled("Recently added", tools, recentHolder);

        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 900, 1, 2));
        row.setOpaque(false);
        row.add(categories);
        row.add(recent);
        return row;
    }

    private void installTableActions() {
        recentTable.getSelectionModel().addListSelectionListener(e -> updateButtons());
        viewButton.addActionListener(e -> withSelected(id -> actions.view(this, id)));
        editButton.addActionListener(e -> withSelected(id -> actions.edit(this, id)));
        deleteButton.addActionListener(e -> withSelected(id -> actions.delete(this, id)));
        recentTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    withSelected(id -> actions.view(DashboardView.this, id));
                }
            }
        });
        recentTable.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "view");
        recentTable.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        recentTable.getActionMap().put("view", action(() -> withSelected(id -> actions.view(this, id))));
        recentTable.getActionMap().put("delete", action(() -> withSelected(id -> actions.delete(this, id))));
        updateButtons();
    }

    private static AbstractAction action(Runnable runnable) {
        return new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                runnable.run();
            }
        };
    }

    private void withSelected(java.util.function.IntConsumer consumer) {
        Activity selected = recentModel.getActivityAt(recentTable.getSelectedRow());
        if (selected != null) {
            consumer.accept(selected.getId());
        }
    }

    private void updateButtons() {
        boolean selected = recentTable.getSelectedRow() >= 0;
        viewButton.setEnabled(selected);
        editButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
    }

    // ================================================================ refresh

    @Override
    public void refresh() {
        stats = dashboard.getDashboardStats();
        DashboardStats s = stats;
        header.setSubtitle("Calculated from your " + s.totalActivities() + " stored "
                + (s.totalActivities() == 1 ? "record" : "records") + " \u00B7 Week: "
                + DateUtil.weekRange(s.weekStart()) + " \u00B7 Month: " + s.monthStart().format(DateUtil.MONTH_YEAR));

        totalCard.setValue(String.valueOf(s.totalActivities()));
        totalCard.setCaption("All activity records");
        completedCard.setValue(String.valueOf(s.completedCount()));
        completedCard.setCaption(share(s.completedCount(), s.totalActivities()) + " of all records");
        pendingCard.setValue(String.valueOf(s.pendingCount()));
        pendingCard.setCaption(s.plannedCount() + " planned \u00B7 " + s.inProgressCount() + " in progress");
        rateCard.setValue(Math.round(s.completionRate()) + "%");
        rateCard.setPercent((int) Math.round(s.completionRate()));
        rateCard.setCaption(s.totalActivities() == 0 ? "No records yet"
                : s.completedCount() + " of " + s.totalActivities() + " completed");
        durationCard.setValue(DateUtil.formatMinutes(s.completedMinutes()));
        durationCard.setCaption("All completed activities");
        weekCard.setValue(DateUtil.formatMinutes(s.weekMinutes()));
        weekCard.setCaption(DateUtil.weekRange(s.weekStart()));
        monthCard.setValue(DateUtil.formatMinutes(s.monthMinutes()));
        monthCard.setCaption(s.monthStart().format(DateUtil.MONTH_YEAR));
        goalsCard.setValue(String.valueOf(s.activeGoals()));
        goalsCard.setCaption(s.completedGoals() + " completed \u00B7 " + (s.activeGoals() + s.completedGoals()) + " in total");

        ActivityHeatmap heatmap = dashboard.getActivityHeatmap();
        heatmapChart.setHeatmap(heatmap);
        heatTotal.setText(String.valueOf(heatmap.totalCompleted()));
        heatActiveDays.setText(String.valueOf(heatmap.activeDays()));
        heatCurrentStreak.setText(days(heatmap.currentStreak()));
        heatLongestStreak.setText(days(heatmap.longestStreak()));

        showRange();
        statusBar.setParts(List.of(
                new Part("Completed", s.completedCount(), Token.SUCCESS, Token.LABEL_ON_FILL),
                new Part("In Progress", s.inProgressCount(), Token.WARNING, Token.LABEL_ON_WARNING),
                new Part("Planned", s.plannedCount(), Token.NEUTRAL_STATUS, Token.LABEL_ON_FILL)));

        List<RankedBarList.Row> rows = new ArrayList<>();
        for (CategoryStat stat : s.categoryStats()) {
            rows.add(new RankedBarList.Row(stat.name(), stat.activityCount(), stat.name() + " \u00B7 "
                    + stat.activityCount() + (stat.activityCount() == 1 ? " activity" : " activities")
                    + " \u00B7 " + DateUtil.formatMinutes(stat.completedMinutes()) + " completed"));
        }
        categoryList.setRows(rows);
        categoryTimeChart.setSlices(categorySlices(s.categoryTimeStats()),
                DateUtil.formatMinutes(s.completedMinutes()), "completed");
        // priority keeps its natural order; the darkest shade is High, as on the priority badges
        priorityChart.setSlices(List.of(
                countSlice(Priority.HIGH.getLabel(), s.highPriorityCount(), Token.CHART_SERIES_1),
                countSlice(Priority.MEDIUM.getLabel(), s.mediumPriorityCount(), Token.CHART_SERIES_3),
                countSlice(Priority.LOW.getLabel(), s.lowPriorityCount(), Token.CHART_SERIES_5)),
                String.valueOf(s.totalActivities()), s.totalActivities() == 1 ? "activity" : "activities");
        goalList.setGoals(s.goalProgress(), goalId -> navigation.openGoal(goalId));

        int selectedId = selectedId();
        recentModel.setRows(s.recentActivities());
        recentCards.show(recentHolder, s.recentActivities().isEmpty() ? "empty" : "table");
        int row = recentModel.rowOf(selectedId);
        if (row >= 0) {
            recentTable.setRowSelectionInterval(row, row);
        }
        updateButtons();

        undoButton.setEnabled(activities.canUndo());
        undoButton.setToolTipText(activities.canUndo() ? activities.describeNextUndo() + " (Ctrl+Z)" : "Nothing to undo");
        revalidate();
        repaint();
    }

    private int selectedId() {
        Activity selected = recentModel.getActivityAt(recentTable.getSelectedRow());
        return selected == null ? -1 : selected.getId();
    }

    private void showRange() {
        if (stats == null) {
            return;
        }
        Range range = rangeControl.getSelected();
        List<ChartPoint> points = switch (range) {
            case DAYS -> stats.dailySeries();
            case WEEKS -> stats.weeklySeries();
            case MONTHS -> stats.monthlySeries();
        };
        barChart.setPoints(points);
        chartCaption.setText(range.caption);
    }

    /**
     * Slices of the time-by-category donut. The list arrives most time first, and the shades
     * run from darkest to lightest in that order. Five categories fit; with more, the first
     * four keep their own slice and the rest are added together as "n other categories".
     */
    private static List<Slice> categorySlices(List<CategoryStat> stats) {
        Token[] shades = {Token.CHART_SERIES_1, Token.CHART_SERIES_2, Token.CHART_SERIES_3,
                Token.CHART_SERIES_4, Token.CHART_SERIES_5};
        boolean fold = stats.size() > shades.length;
        int ownSlices = fold ? shades.length - 1 : stats.size();

        List<Slice> slices = new ArrayList<>();
        for (int i = 0; i < ownSlices; i++) {
            CategoryStat stat = stats.get(i);
            slices.add(new Slice(stat.name(), stat.completedMinutes(),
                    DateUtil.formatMinutes(stat.completedMinutes()), shades[i]));
        }
        if (fold) {
            int otherMinutes = 0;
            for (int i = ownSlices; i < stats.size(); i++) {
                otherMinutes += stats.get(i).completedMinutes();
            }
            slices.add(new Slice((stats.size() - ownSlices) + " other categories", otherMinutes,
                    DateUtil.formatMinutes(otherMinutes), shades[shades.length - 1]));
        }
        return slices;
    }

    private static Slice countSlice(String name, int count, Token shade) {
        return new Slice(name, count, String.valueOf(count), shade);
    }

    /** "1 day", "5 days". */
    private static String days(int count) {
        return count + (count == 1 ? " day" : " days");
    }

    /** "40%" share text that never divides by zero. */
    private static String share(int part, int total) {
        return total == 0 ? "0%" : Math.round(part * 100.0 / total) + "%";
    }
}
