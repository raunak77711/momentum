package momentum.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.Card;
import momentum.components.Carousel;
import momentum.components.EmptyStatePanel;
import momentum.components.GoalProgressList;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.ResponsiveLayout;
import momentum.components.StatCard;
import momentum.components.StatusBadge;
import momentum.components.Ui;
import momentum.controller.DashboardController;
import momentum.controller.NavigationController;
import momentum.controller.NavigationController.Page;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.HomeSummary;
import momentum.util.DateUtil;
import momentum.util.ThemeManager.Token;

/**
 * Home screen: a personal overview of today. Every figure comes from
 * {@link DashboardController#getHomeSummary()}, which reads the stored records, and the
 * screen is refreshed after every change.
 */
public class HomeView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final transient DashboardController dashboard;
    private final transient ActivityActions actions;
    private final transient NavigationController navigation;

    private final PageHeader header = new PageHeader(" ", " ");
    private final StatCard progressCard = new StatCard("Today's progress", null).withMeter();
    private final StatCard completedCard = new StatCard("Completed today", Token.SUCCESS);
    private final StatCard pendingCard = new StatCard("Pending today", Token.WARNING);
    private final StatCard weekCard = new StatCard("Productive time this week", null);
    private final JPanel todayList = newList();
    private final Carousel recentCarousel = new Carousel(240, Ui.GAP_M);
    private final JLabel todayCount = Ui.caption("");
    private final GoalProgressList goalList;

    public HomeView(DashboardController dashboard, ActivityActions actions, NavigationController navigation) {
        super(new BorderLayout());
        this.dashboard = dashboard;
        this.actions = actions;
        this.navigation = navigation;
        setOpaque(false);

        JButton newActivity = Ui.primaryButton("New activity", Glyph.PLUS);
        newActivity.setToolTipText("Add an activity (Ctrl+N)");
        newActivity.addActionListener(e -> actions.create(this, dashboard.today(), 0));
        header.addAction(newActivity);

        JButton setGoal = Ui.secondaryButton("Set a goal", Glyph.FLAG);
        setGoal.addActionListener(e -> navigation.navigate(Page.GOALS));
        goalList = new GoalProgressList(3, new EmptyStatePanel(Glyph.FLAG, "No active goals",
                "Goals give your activities a direction.", setGoal));

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(statsRow(), Ui.GAP_XL);
        page.addSection(middleRow(), Ui.GAP_XL);
        page.addSection(recentCard(), 0);
        add(page.inScrollPane(), BorderLayout.CENTER);
    }

    private JComponent statsRow() {
        JPanel row = new JPanel(ResponsiveLayout.grid(Ui.GAP_L, 190, 4, 2, 1));
        row.setOpaque(false);
        row.add(progressCard);
        row.add(completedCard);
        row.add(pendingCard);
        row.add(weekCard);
        return row;
    }

    private JComponent middleRow() {
        JButton allActivities = Ui.linkButton("All activities");
        allActivities.addActionListener(e -> navigation.navigate(Page.ACTIVITIES));
        JPanel todayActions = Ui.row(java.awt.FlowLayout.RIGHT, Ui.GAP_M, todayCount, allActivities);
        Card today = Card.titled("Today's activities", todayActions, todayList);

        JButton allGoals = Ui.linkButton("All goals");
        allGoals.addActionListener(e -> navigation.navigate(Page.GOALS));
        Card goals = Card.titled("Active goals", allGoals, goalList);

        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 860, 3, 2));
        row.setOpaque(false);
        row.add(today);
        row.add(goals);
        return row;
    }

    /** The recently added queue as a carousel: as many cards as fit, the rest one click away. */
    private JComponent recentCard() {
        JLabel note = Ui.caption("The last 5 you added, newest first");
        JPanel actions = Ui.row(java.awt.FlowLayout.RIGHT, Ui.GAP_M, note, recentCarousel.getControls());
        return Card.titled("Recently added", actions, recentCarousel);
    }

    private static JPanel newList() {
        JPanel panel = new JPanel();
        panel.setOpaque(false);
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, -10));
        return panel;
    }

    // ================================================================ refresh

    @Override
    public void refresh() {
        HomeSummary summary = dashboard.getHomeSummary();
        header.setTitle(dashboard.greeting() + ", " + summary.firstName());
        header.setSubtitle(summary.today().format(DateUtil.LONG));

        int todayTotal = summary.todayActivities().size();
        progressCard.setValue(summary.todayCompletionPercent() + "%");
        progressCard.setPercent(summary.todayCompletionPercent());
        progressCard.setCaption(todayTotal == 0 ? "Nothing planned for today"
                : summary.todayCompleted() + " of " + todayTotal + " activities completed");
        completedCard.setValue(String.valueOf(summary.todayCompleted()));
        completedCard.setCaption(DateUtil.formatMinutes(summary.todayCompletedMinutes()) + " of focused time");
        pendingCard.setValue(String.valueOf(summary.todayPending()));
        pendingCard.setCaption("Planned or in progress");
        weekCard.setValue(DateUtil.formatMinutes(summary.weekMinutes()));
        weekCard.setCaption("Completed, " + DateUtil.weekRange(summary.today()));
        todayCount.setText(todayTotal == 0 ? "" : todayTotal + (todayTotal == 1 ? " activity" : " activities"));

        fillToday(summary.todayActivities());
        fillRecent(summary.recentActivities());
        goalList.setGoals(summary.activeGoals(), goalId -> navigation.openGoal(goalId));
        revalidate();
        repaint();
    }

    private void fillToday(List<Activity> activities) {
        todayList.removeAll();
        if (activities.isEmpty()) {
            JButton plan = Ui.secondaryButton("Plan an activity", Glyph.PLUS);
            plan.addActionListener(e -> actions.create(this, dashboard.today(), 0));
            addRow(todayList, new EmptyStatePanel(Glyph.CALENDAR, "Nothing planned for today",
                    "Add an activity to start building momentum.", plan));
        }
        for (Activity activity : activities) {
            StatusBadge badge = new StatusBadge();
            badge.setStatus(activity.getStatus());
            boolean done = activity.isCompleted();
            JButton tick = ActivityRow.tickButton(done, (done ? "Mark not done: " : "Mark completed: ")
                    + activity.getTitle(), () -> actions.changeStatus(this, activity.getId(),
                    done ? ActivityStatus.PLANNED : ActivityStatus.COMPLETED));
            String caption = actions.getController().getCategoryName(activity.getCategoryId()) + " \u00B7 "
                    + DateUtil.formatMinutes(activity.getDurationMinutes()) + " \u00B7 " + activity.getPriority().getLabel()
                    + " priority";
            addRow(todayList, new ActivityRow(activity.getTitle(), caption, activity.isSample(), badge, tick,
                    () -> actions.view(this, activity.getId())));
        }
    }

    private void fillRecent(List<Activity> activities) {
        List<JComponent> cards = new ArrayList<>();
        if (activities.isEmpty()) {
            cards.add(new EmptyStatePanel(Glyph.INBOX, "No activities yet", "Activities you add will appear here.",
                    null));
        }
        for (Activity activity : activities) {
            String details = actions.getController().getCategoryName(activity.getCategoryId()) + " \u00B7 "
                    + DateUtil.formatMinutes(activity.getDurationMinutes()) + (activity.isSample() ? " \u00B7 Sample" : "");
            String when = activity.getDate().format(DateUtil.SHORT) + " \u00B7 Added "
                    + DateUtil.relativePhrase(activity.getCreatedAt().toLocalDate(), dashboard.today());
            cards.add(new RecentActivityCard(activity.getTitle(), activity.getStatus(), details, when,
                    () -> actions.view(this, activity.getId())));
        }
        recentCarousel.setCards(cards);
    }

    private static void addRow(JPanel list, JComponent row) {
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        if (list.getComponentCount() > 0) {
            list.add(Box.createVerticalStrut(2));
        }
        list.add(row);
    }
}
