package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.ScrollPaneConstants;
import javax.swing.table.AbstractTableModel;

import momentum.components.BarChart;
import momentum.components.Card;
import momentum.components.EmptyStatePanel;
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
import momentum.controller.AdminDashboardController;
import momentum.controller.AdminData;
import momentum.controller.AdminNavigationController;
import momentum.controller.AdminNavigationController.Page;
import momentum.model.AccountSummary;
import momentum.model.AdminStats;
import momentum.model.CategoryStat;
import momentum.util.DateUtil;
import momentum.util.ThemeManager.Token;

/**
 * First page of the Admin Console: figures, charts and the latest records and accounts of the
 * whole installation. Everything is calculated by {@link AdminDashboardController} from the
 * stored records each time the page refreshes, which happens after every change.
 */
public class AdminOverviewView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final String WEEKS = "Weeks";
    private static final String MONTHS = "Months";

    private final transient AdminDashboardController dashboard;
    private final transient AdminRecordActions actions;
    private final transient AdminNavigationController navigation;

    private final PageHeader header = new PageHeader("Overview", " ");
    private final StatCard usersCard = new StatCard("Registered users", null);
    private final StatCard recordsCard = new StatCard("Activity records", null);
    private final StatCard rateCard = new StatCard("Completion rate", null).withMeter();
    private final StatCard completedCard = new StatCard("Completed", Token.SUCCESS);
    private final StatCard inProgressCard = new StatCard("In progress", Token.WARNING);
    private final StatCard plannedCard = new StatCard("Planned", Token.NEUTRAL_STATUS);
    private final StatCard hoursCard = new StatCard("Total productive time", null);
    private final StatCard weekCard = new StatCard("This week", null);
    private final StatCard monthCard = new StatCard("This month", null);

    private final SegmentedControl<String> rangeControl = new SegmentedControl<>(List.of(WEEKS, MONTHS));
    private final BarChart barChart = new BarChart();
    private final JLabel chartCaption = Ui.caption(" ");
    private final SegmentedBar statusBar = new SegmentedBar();
    private final RankedBarList categoryList = new RankedBarList();

    private final AdminRecordTableModel recordModel = new AdminRecordTableModel();
    private final StyledTable recordTable = recordModel.createTable("Recently added records");
    private final CardLayout recordCards = new CardLayout();
    private final JPanel recordHolder = new JPanel(recordCards);
    private final UserTableModel userModel = new UserTableModel();
    private final StyledTable userTable = new StyledTable(userModel);
    private final CardLayout userCards = new CardLayout();
    private final JPanel userHolder = new JPanel(userCards);

    private transient AdminStats stats;

    public AdminOverviewView(AdminDashboardController dashboard, AdminData data,
                             AdminNavigationController navigation) {
        super(new BorderLayout());
        this.dashboard = dashboard;
        this.actions = new AdminRecordActions(data);
        this.navigation = navigation;
        setOpaque(false);

        JButton reload = Ui.secondaryButton("Reload", Glyph.REFRESH);
        reload.setToolTipText("Read all files from disk again");
        reload.addActionListener(e -> navigation.reload());
        header.addAction(reload);

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(statTiles(), Ui.GAP_L);
        page.addSection(chartRow(), Ui.GAP_L);
        page.addSection(recentRow(), 0);
        add(page.inScrollPane(), BorderLayout.CENTER);

        rangeControl.setSelected(WEEKS);
        rangeControl.getAccessibleContext().setAccessibleName("Period of the chart");
        rangeControl.addSelectionListener(range -> showRange());
    }

    // ================================================================ layout

    /** Three rows of three: size of the installation, status of the records, completed time. */
    private JComponent statTiles() {
        JPanel grid = new JPanel(ResponsiveLayout.grid(Ui.GAP_L, 180, 3, 1));
        grid.setOpaque(false);
        for (StatCard card : new StatCard[] {usersCard, recordsCard, rateCard, completedCard, inProgressCard,
                plannedCard, hoursCard, weekCard, monthCard}) {
            grid.add(card);
        }
        return grid;
    }

    private JComponent chartRow() {
        JPanel chart = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        chart.add(barChart, BorderLayout.CENTER);
        chart.add(chartCaption, BorderLayout.SOUTH);

        JPanel side = Ui.transparent(new BorderLayout(0, Ui.GAP_L));
        side.add(Card.titled("Status distribution", null, statusBar), BorderLayout.NORTH);
        side.add(Card.titled("Category distribution", Ui.caption("Records of all users"), categoryList),
                BorderLayout.CENTER);
        return columns(Card.titled("Productive time of all users", rangeControl, chart), side);
    }

    private JComponent recentRow() {
        for (int column : new int[] {AdminRecordTableModel.COL_ID, AdminRecordTableModel.COL_CATEGORY,
                AdminRecordTableModel.COL_DURATION, AdminRecordTableModel.COL_PRIORITY}) {
            ActivityTableModel.hideColumn(recordTable, column);
        }
        recordTable.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    actions.view(AdminOverviewView.this, recordModel.getRecordAt(recordTable.getSelectedRow()));
                }
            }
        });
        userTable.getColumnModel().getColumn(0).setCellRenderer(StyledTable.titleRenderer());
        userTable.getColumnModel().getColumn(1).setCellRenderer(StyledTable.textRenderer(true));
        userTable.getColumnModel().getColumn(2).setCellRenderer(StyledTable.accountStateRenderer());
        userTable.setColumnWidth(0, 120, 90);
        userTable.setColumnWidth(1, 110, 104);
        userTable.setColumnWidth(2, 126, 122);
        userTable.getAccessibleContext().setAccessibleName("Recently registered users");

        fill(recordHolder, recordTable, new EmptyStatePanel(Glyph.INBOX, "No activity records yet",
                "The five most recently added records appear here.", null));
        fill(userHolder, userTable, new EmptyStatePanel(Glyph.USERS, "No users yet",
                "Accounts appear here when somebody registers.", null));
        JButton allRecords = Ui.linkButton("All records");
        allRecords.addActionListener(e -> navigation.navigate(Page.RECORDS));
        JButton allUsers = Ui.linkButton("All users");
        allUsers.addActionListener(e -> navigation.navigate(Page.USERS));
        return columns(Card.titled("Recently added records", allRecords, recordHolder),
                Card.titled("Recently registered users", allUsers, userHolder));
    }

    private static JComponent columns(JComponent left, JComponent right) {
        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 900, 1.7, 1));
        row.setOpaque(false);
        row.add(left);
        row.add(right);
        return row;
    }

    /** A table for up to five rows, or the message when there are none. */
    private static void fill(JPanel holder, StyledTable table, EmptyStatePanel empty) {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setVerticalScrollBarPolicy(ScrollPaneConstants.VERTICAL_SCROLLBAR_NEVER);
        table.setPreferredScrollableViewportSize(
                new Dimension(320, table.getRowHeight() * AdminDashboardController.RECENT));
        holder.setOpaque(false);
        holder.add(scroll, "table");
        holder.add(empty, "empty");
    }

    // ================================================================ refresh

    @Override
    public void refresh() {
        stats = dashboard.getStats();
        AdminStats s = stats;
        header.setSubtitle("Calculated from the stored records of " + count(s.userCount(), "user account"));

        usersCard.setValue(String.valueOf(s.userCount()));
        usersCard.setCaption(s.activeUserCount() + " active \u00B7 plus " + count(s.adminCount(), "administrator"));
        recordsCard.setValue(String.valueOf(s.totalActivities()));
        recordsCard.setCaption("In all user accounts");
        rateCard.setValue(Math.round(s.completionRate()) + "%");
        rateCard.setPercent((int) Math.round(s.completionRate()));
        rateCard.setCaption(s.totalActivities() == 0 ? "No records yet"
                : s.completedCount() + " of " + s.totalActivities() + " completed");
        completedCard.setValue(String.valueOf(s.completedCount()));
        completedCard.setCaption(share(s.completedCount(), s.totalActivities()));
        inProgressCard.setValue(String.valueOf(s.inProgressCount()));
        inProgressCard.setCaption(share(s.inProgressCount(), s.totalActivities()));
        plannedCard.setValue(String.valueOf(s.plannedCount()));
        plannedCard.setCaption(share(s.plannedCount(), s.totalActivities()));
        hoursCard.setValue(DateUtil.formatMinutes(s.completedMinutes()));
        hoursCard.setCaption("All completed activities");
        weekCard.setValue(DateUtil.formatMinutes(s.weekMinutes()));
        weekCard.setCaption(DateUtil.weekRange(s.weekStart()));
        monthCard.setValue(DateUtil.formatMinutes(s.monthMinutes()));
        monthCard.setCaption(s.monthStart().format(DateUtil.MONTH_YEAR));

        showRange();
        statusBar.setParts(List.of(
                new Part("Completed", s.completedCount(), Token.SUCCESS, Token.LABEL_ON_FILL),
                new Part("In Progress", s.inProgressCount(), Token.WARNING, Token.LABEL_ON_WARNING),
                new Part("Planned", s.plannedCount(), Token.NEUTRAL_STATUS, Token.LABEL_ON_FILL)));
        List<RankedBarList.Row> rows = new ArrayList<>();
        for (CategoryStat stat : s.categoryStats()) {
            rows.add(new RankedBarList.Row(stat.name(), stat.activityCount(), stat.name() + " \u00B7 "
                    + count(stat.activityCount(), "record") + " \u00B7 "
                    + DateUtil.formatMinutes(stat.completedMinutes()) + " completed"));
        }
        categoryList.setRows(rows);

        recordModel.setRows(s.recentActivities());
        recordCards.show(recordHolder, s.recentActivities().isEmpty() ? "empty" : "table");
        userModel.setRows(s.recentUsers());
        userCards.show(userHolder, s.recentUsers().isEmpty() ? "empty" : "table");
        revalidate();
        repaint();
    }

    private void showRange() {
        if (stats == null) {
            return;
        }
        boolean weeks = WEEKS.equals(rangeControl.getSelected());
        barChart.setPoints(weeks ? stats.weeklySeries() : stats.monthlySeries());
        chartCaption.setText(weeks ? "Completed time per week (Monday\u2013Sunday) \u00B7 last 8 weeks"
                : "Completed time per calendar month \u00B7 last 6 months");
    }

    private static String count(int number, String noun) {
        return number + " " + noun + (number == 1 ? "" : "s");
    }

    private static String share(int part, int total) {
        return (total == 0 ? 0 : Math.round(part * 100.0 / total)) + "% of all records";
    }

    /** Username, registration date and state of the newest accounts. */
    private static final class UserTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"Username", "Registered", "Status"};
        private transient List<AccountSummary> rows = new ArrayList<>();

        void setRows(List<AccountSummary> newRows) {
            rows = new ArrayList<>(newRows);
            fireTableDataChanged();
        }

        @Override
        public int getRowCount() {
            return rows.size();
        }

        @Override
        public int getColumnCount() {
            return COLUMNS.length;
        }

        @Override
        public String getColumnName(int column) {
            return COLUMNS[column];
        }

        @Override
        public Object getValueAt(int row, int column) {
            AccountSummary account = rows.get(row);
            return switch (column) {
                case 0 -> new StyledTable.TitleCell("@" + account.username(), false);
                case 1 -> account.createdAt().toLocalDate().format(DateUtil.SHORT);
                default -> account.active();
            };
        }
    }
}
