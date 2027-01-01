package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.time.LocalDate;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.Card;
import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.ResponsiveLayout;
import momentum.components.StyledTable;
import momentum.components.Ui;
import momentum.controller.ActivityController;
import momentum.controller.ActivityQuery;
import momentum.controller.QueryResult;
import momentum.model.Activity;
import momentum.model.Category;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.ValidationException;

/**
 * Activity management: the JTable of records with create, read, update, delete and undo,
 * plus search (binary search for exact matches, linear search for partial matches),
 * category and status filters and merge sort by date, duration or priority. The view only
 * builds an {@link ActivityQuery}; the controller runs the algorithms and reports how long
 * each step took, which is shown under the toolbar.
 */
public class ActivityView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final int DETAILS_BREAKPOINT = 1040;

    private final transient ActivityController controller;
    private final transient ActivityActions actions;

    private final PageHeader header = new PageHeader("Activities", " ");
    private final JButton undoButton = Ui.secondaryButton("Undo", Glyph.UNDO);

    private final transient ActivitySearchControls search =
            new ActivitySearchControls("Search activities", this::refresh);
    private final JComboBox<Choice> categoryBox = new JComboBox<>();
    private final JButton clearButton = Ui.linkButton("Clear");

    private final JLabel resultLabel = Ui.label(" ", ThemeManager.semibold(12.5f), Token.TEXT_PRIMARY);
    private final JLabel algorithmLabel = Ui.caption(" ");

    private final ActivityTableModel model;
    private final StyledTable table;
    private final CardLayout tableCards = new CardLayout();
    private final JPanel tableHolder = new JPanel(tableCards);
    private final EmptyStatePanel noMatches;
    private final EmptyStatePanel noRecords;
    private final ActivityDetailsPanel details;
    private final JPanel detailsHolder = Ui.transparent(new BorderLayout());

    private boolean updating;

    public ActivityView(ActivityController controller, ActivityActions actions) {
        super(new BorderLayout());
        this.controller = controller;
        this.actions = actions;
        setOpaque(false);

        model = new ActivityTableModel(controller);
        table = model.createTable();
        details = new ActivityDetailsPanel(controller, actions);

        JButton addFirst = Ui.primaryButton("New activity", Glyph.PLUS);
        addFirst.addActionListener(e -> createActivity());
        noRecords = new EmptyStatePanel(Glyph.INBOX, "No activities yet",
                "Add your first activity to start tracking your progress.", addFirst);
        JButton clearAll = Ui.secondaryButton("Clear search and filters", Glyph.CLOSE);
        clearAll.addActionListener(e -> clearSearchAndFilters());
        noMatches = new EmptyStatePanel(Glyph.SEARCH, "No matching activities",
                "Try a different search, or clear the filters.", clearAll);

        undoButton.addActionListener(e -> actions.undo(this));
        JButton newActivity = Ui.primaryButton("New activity", Glyph.PLUS);
        newActivity.setToolTipText("Add an activity (Ctrl+N)");
        newActivity.addActionListener(e -> createActivity());
        header.addAction(undoButton);
        header.addAction(newActivity);

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(toolbar(), Ui.GAP_M);
        page.addSection(resultLine(), Ui.GAP_M);
        page.addFillSection(tableCard());
        add(page.inScrollPane(), BorderLayout.CENTER);

        categoryBox.addActionListener(e -> {
            if (!updating) {
                refresh();
            }
        });
        clearButton.addActionListener(e -> clearSearchAndFilters());
        search.moveDownTo(table);
        installTableBehaviour();
    }

    // ================================================================ layout

    private JComponent toolbar() {
        categoryBox.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        categoryBox.getAccessibleContext().setAccessibleName("Filter by category");
        // a fixed width keeps the toolbar steady when long category names are added
        categoryBox.setPrototypeDisplayValue(new Choice(0, "Personal Development"));
        JPanel filters = Ui.row(FlowLayout.LEFT, Ui.GAP_S, ActivitySearchControls.rowLabel(Glyph.FILTER, "Filter"),
                categoryBox, search.getStatusBox());
        filters.setBorder(BorderFactory.createEmptyBorder(0, -Ui.GAP_S, 0, 0));
        // filters and sorting sit side by side, and on two lines when the window is narrow
        JPanel filterRow = new JPanel(ResponsiveLayout.columns(Ui.GAP_S, 780, 1.1, 1));
        filterRow.setOpaque(false);
        filterRow.add(Ui.leftCentered(filters));
        filterRow.add(Ui.leftCentered(search.sortRow()));

        Card card = new Card(new BorderLayout(0, Ui.GAP_M), 14);
        card.add(search.searchRow(), BorderLayout.NORTH);
        card.add(filterRow, BorderLayout.CENTER);
        return card;
    }

    private JComponent resultLine() {
        JPanel line = Ui.transparent(new BorderLayout(Ui.GAP_L, 0));
        line.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 4));
        line.add(Ui.row(FlowLayout.LEFT, Ui.GAP_M, resultLabel, clearButton), BorderLayout.WEST);
        clearButton.setText("Clear search and filters");
        line.add(ActivitySearchControls.algorithmLine(algorithmLabel), BorderLayout.CENTER);
        return line;
    }

    private JComponent tableCard() {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        tableHolder.setOpaque(false);
        tableHolder.add(scroll, "table");
        tableHolder.add(noMatches, "noMatches");
        tableHolder.add(noRecords, "noRecords");

        detailsHolder.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 1, 0, 0, ThemeManager.border()),
                BorderFactory.createEmptyBorder(20, 22, 18, 20)));
        detailsHolder.add(details, BorderLayout.CENTER);
        detailsHolder.setPreferredSize(new Dimension(310, 420));

        Card card = new Card(new BorderLayout(), 1);
        card.add(tableHolder, BorderLayout.CENTER);
        card.add(detailsHolder, BorderLayout.EAST);
        card.setPreferredSize(new Dimension(600, 460));
        card.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                boolean wide = card.getWidth() >= DETAILS_BREAKPOINT;
                if (detailsHolder.isVisible() != wide) {
                    detailsHolder.setVisible(wide);
                    card.revalidate();
                }
            }
        });
        return card;
    }

    // ================================================================ search and filters

    private void clearSearchAndFilters() {
        search.clear();
        updating = true;
        categoryBox.setSelectedIndex(0);
        updating = false;
        refresh();
    }

    // ================================================================ table behaviour

    private void installTableBehaviour() {
        table.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) {
                details.setActivity(model.getActivityAt(table.getSelectedRow()));
            }
        });
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2 && table.getSelectedRow() >= 0) {
                    openSelected();
                }
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "open");
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        table.getActionMap().put("open", ActivitySearchControls.action(this::openSelected));
        table.getActionMap().put("delete", ActivitySearchControls.action(() -> {
            Activity selected = selectedActivity();
            if (selected != null) {
                actions.delete(this, selected.getId());
            }
        }));
    }

    /** Wide window: edit directly (details are visible). Narrow window: show the details dialog. */
    private void openSelected() {
        Activity selected = selectedActivity();
        if (selected == null) {
            return;
        }
        if (detailsHolder.isVisible()) {
            actions.edit(this, selected.getId());
        } else {
            actions.view(this, selected.getId());
        }
    }

    private Activity selectedActivity() {
        return model.getActivityAt(table.getSelectedRow());
    }

    private void createActivity() {
        Choice category = (Choice) categoryBox.getSelectedItem();
        Activity created = actions.create(this, null, category == null ? 0 : category.id());
        if (created != null) {
            select(created.getId());
        }
    }

    /** Moves keyboard focus to the search box (Ctrl+F). */
    public void focusSearch() {
        search.focusSearch();
    }

    /**
     * Shows the activities completed on one day (opened from the Dashboard heatmap): an exact
     * search by date, which uses binary search, combined with the Completed status filter.
     */
    public void showCompletedOn(LocalDate date) {
        search.searchCompletedOn(date);
        updating = true;
        categoryBox.setSelectedIndex(0);
        updating = false;
        refresh();
    }

    /** Selects the row of this activity if it is currently displayed. */
    public void select(int activityId) {
        int row = model.rowOf(activityId);
        if (row >= 0) {
            table.setRowSelectionInterval(row, row);
            table.scrollRectToVisible(table.getCellRect(row, 0, true));
        }
    }

    // ================================================================ refresh

    private void refreshCategories() {
        Choice selected = (Choice) categoryBox.getSelectedItem();
        int selectedId = selected == null ? 0 : selected.id();
        updating = true;
        categoryBox.removeAllItems();
        categoryBox.addItem(new Choice(0, "All categories"));
        int index = 0;
        List<Category> categories = controller.getCategories();
        for (int i = 0; i < categories.size(); i++) {
            Category category = categories.get(i);
            categoryBox.addItem(new Choice(category.getId(), category.getName()));
            if (category.getId() == selectedId) {
                index = i + 1;
            }
        }
        categoryBox.setSelectedIndex(index);
        updating = false;
    }

    @Override
    public void refresh() {
        refreshCategories();
        Activity selected = selectedActivity();
        int selectedId = selected == null ? -1 : selected.getId();

        int total = controller.getAllActivities().size();
        header.setSubtitle(total + (total == 1 ? " record" : " records")
                + " \u00B7 search, filter and sort your activity history");
        undoButton.setEnabled(controller.canUndo());
        undoButton.setToolTipText(controller.canUndo() ? controller.describeNextUndo() + " (Ctrl+Z)" : "Nothing to undo");

        Choice category = (Choice) categoryBox.getSelectedItem();
        ActivityQuery query = search.buildQuery(category == null ? 0 : category.id());
        search.showDateIncomplete(false);
        QueryResult<Activity> result;
        try {
            result = controller.query(query);
        } catch (ValidationException e) {
            // e.g. an incomplete date typed in "Exact date" mode
            search.showDateIncomplete(true);
            model.setRows(List.of());
            resultLabel.setText("Waiting for a complete date");
            algorithmLabel.setText("Binary search by date needs a full date such as "
                    + controller.today() + ".");
            noMatches.setText("Enter a complete date", "Type the date as YYYY-MM-DD, e.g. " + controller.today() + ".");
            tableCards.show(tableHolder, "noMatches");
            details.setActivity(null);
            return;
        }
        model.setRows(result.rows());
        boolean filtering = query.categoryId() != 0 || query.status() != null || query.hasSearch();
        clearButton.setVisible(filtering);
        resultLabel.setText(ActivitySearchControls.describeCount(result.rows().size(), total, filtering,
                total == 1 ? "activity" : "activities"));
        algorithmLabel.setText(ActivitySearchControls.describeAlgorithm(query, result));
        algorithmLabel.setToolTipText(algorithmLabel.getText());

        if (total == 0) {
            tableCards.show(tableHolder, "noRecords");
        } else if (result.rows().isEmpty()) {
            noMatches.setText("No matching activities", "Try a different search, or clear the filters.");
            tableCards.show(tableHolder, "noMatches");
        } else {
            tableCards.show(tableHolder, "table");
        }
        int row = model.rowOf(selectedId);
        if (row >= 0) {
            table.setRowSelectionInterval(row, row);
        } else {
            table.clearSelection();
            details.setActivity(null);
        }
        if (row >= 0) {
            details.setActivity(model.getActivityAt(row));
        }
    }
}
