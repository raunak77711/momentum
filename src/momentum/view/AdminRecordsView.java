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
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.table.TableColumn;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.Card;
import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.ResponsiveLayout;
import momentum.components.StyledTable;
import momentum.components.Ui;
import momentum.controller.AdminData;
import momentum.controller.QueryResult;
import momentum.controller.RecordManagementController;
import momentum.controller.RecordQuery;
import momentum.controller.RecordQuery.DateFilter;
import momentum.model.ActivityRecord;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.ValidationException;

/**
 * Activity records of all accounts: filter by account, category, status and date, search and
 * sort with the coursework algorithms, and create, view, edit, delete and undo.
 */
public class AdminRecordsView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final String ALL_USERS = "All users";
    private static final String ALL_CATEGORIES = "All categories";
    /** Below this width ID and category make room for the title (both are also in the details). */
    private static final int ALL_COLUMNS_WIDTH = 800;

    private final transient AdminData data;
    private final transient RecordManagementController records;
    private final transient AdminRecordActions actions;

    private final PageHeader header = new PageHeader("Activity Records", " ");
    private final JButton undoButton = Ui.secondaryButton("Undo", Glyph.UNDO);
    private final transient ActivitySearchControls search =
            new ActivitySearchControls("Search all records", this::refresh);
    private final JComboBox<String> ownerBox = new JComboBox<>();
    private final JComboBox<String> categoryBox = new JComboBox<>();
    private final JComboBox<DateFilter> dateBox = new JComboBox<>(DateFilter.values());
    private final JButton clearButton = Ui.linkButton("Clear search and filters");
    private final JLabel resultLabel = Ui.label(" ", ThemeManager.semibold(12.5f), Token.TEXT_PRIMARY);
    private final JLabel algorithmLabel = Ui.caption(" ");

    private final AdminRecordTableModel model = new AdminRecordTableModel();
    private final StyledTable table = model.createTable("Activity records");
    private final TableColumn idColumn = table.getColumnModel().getColumn(AdminRecordTableModel.COL_ID);
    private final TableColumn categoryColumn = table.getColumnModel().getColumn(AdminRecordTableModel.COL_CATEGORY);
    private final CardLayout tableCards = new CardLayout();
    private final JPanel tableHolder = new JPanel(tableCards);
    private final EmptyStatePanel noMatches;
    private final JButton viewButton = Ui.iconButton(Glyph.LIST, "View details");
    private final JButton editButton = Ui.iconButton(Glyph.EDIT, "Edit");
    private final JButton deleteButton = Ui.iconButton(Glyph.TRASH, "Delete");
    private boolean updating;

    public AdminRecordsView(AdminData data, RecordManagementController records) {
        super(new BorderLayout());
        this.data = data;
        this.records = records;
        this.actions = new AdminRecordActions(data);
        setOpaque(false);

        undoButton.addActionListener(e -> actions.undo(this));
        JButton newRecord = Ui.primaryButton("New record", Glyph.PLUS);
        newRecord.setToolTipText("Add a record for one account (Ctrl+N)");
        newRecord.addActionListener(e -> createRecord());
        header.addAction(undoButton);
        header.addAction(newRecord);

        JButton clearAll = Ui.secondaryButton("Clear search and filters", Glyph.CLOSE);
        clearAll.addActionListener(e -> clearSearchAndFilters());
        noMatches = new EmptyStatePanel(Glyph.SEARCH, "No matching records",
                "Try a different search, or clear the filters.", clearAll);

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(toolbar(), Ui.GAP_M);
        page.addSection(resultLine(), Ui.GAP_S);
        page.addFillSection(tableCard());
        add(page.inScrollPane(), BorderLayout.CENTER);

        ownerBox.addActionListener(e -> refreshIfReady());
        categoryBox.addActionListener(e -> refreshIfReady());
        dateBox.addActionListener(e -> refreshIfReady());
        clearButton.addActionListener(e -> clearSearchAndFilters());
        search.moveDownTo(table);
        installTableBehaviour();
    }

    // ================================================================ layout

    private JComponent toolbar() {
        for (JComboBox<?> box : List.of(ownerBox, categoryBox, dateBox)) {
            box.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        }
        ownerBox.getAccessibleContext().setAccessibleName("Filter by user");
        categoryBox.getAccessibleContext().setAccessibleName("Filter by category");
        dateBox.getAccessibleContext().setAccessibleName("Filter by date");
        ownerBox.setPrototypeDisplayValue("long.username");
        categoryBox.setPrototypeDisplayValue("Personal Growth");
        dateBox.setPrototypeDisplayValue(DateFilter.LAST_30_DAYS);
        JPanel filters = Ui.row(FlowLayout.LEFT, Ui.GAP_S, ActivitySearchControls.rowLabel(Glyph.FILTER, "Filter"),
                ownerBox, categoryBox, search.getStatusBox(), dateBox);
        filters.setBorder(BorderFactory.createEmptyBorder(0, -Ui.GAP_S, 0, 0));
        // filters and sorting sit side by side, and on two lines when the window is narrow
        JPanel filterRow = new JPanel(ResponsiveLayout.columns(Ui.GAP_S, 1060, 2.4, 1));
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
        line.setBorder(BorderFactory.createEmptyBorder(0, 4, 0, 0));
        line.add(Ui.leftCentered(Ui.row(FlowLayout.LEFT, Ui.GAP_M, resultLabel, clearButton)), BorderLayout.WEST);
        line.add(ActivitySearchControls.algorithmLine(algorithmLabel), BorderLayout.CENTER);
        line.add(Ui.row(FlowLayout.RIGHT, 2, viewButton, editButton, deleteButton), BorderLayout.EAST);
        return line;
    }

    private JComponent tableCard() {
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        tableHolder.setOpaque(false);
        tableHolder.add(scroll, "table");
        tableHolder.add(noMatches, "noMatches");
        tableHolder.add(new EmptyStatePanel(Glyph.INBOX, "No activity records yet",
                "Records appear here as soon as a user or an administrator adds one.", null), "noRecords");

        Card card = new Card(new BorderLayout(), 1);
        card.add(tableHolder, BorderLayout.CENTER);
        card.setPreferredSize(new Dimension(600, 400));
        card.addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                showAllColumns(card.getWidth() >= ALL_COLUMNS_WIDTH);
            }
        });
        return card;
    }

    private void showAllColumns(boolean show) {
        boolean shown = table.getColumnCount() == model.getColumnCount();
        if (show && !shown) {
            table.addColumn(idColumn); // a column is always added at the end
            table.moveColumn(table.getColumnCount() - 1, AdminRecordTableModel.COL_ID);
            table.addColumn(categoryColumn);
            table.moveColumn(table.getColumnCount() - 1, AdminRecordTableModel.COL_CATEGORY);
        } else if (!show && shown) {
            table.removeColumn(idColumn);
            table.removeColumn(categoryColumn);
        }
    }

    // ================================================================ behaviour

    private void installTableBehaviour() {
        viewButton.addActionListener(e -> actions.view(this, selected()));
        editButton.addActionListener(e -> actions.edit(this, selected()));
        deleteButton.addActionListener(e -> actions.delete(this, selected()));
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    actions.view(AdminRecordsView.this, selected());
                }
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "view");
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        table.getActionMap().put("view", ActivitySearchControls.action(() -> actions.view(this, selected())));
        table.getActionMap().put("delete", ActivitySearchControls.action(() -> actions.delete(this, selected())));
        updateButtons();
    }

    private ActivityRecord selected() {
        return model.getRecordAt(table.getSelectedRow());
    }

    private void updateButtons() {
        boolean selected = table.getSelectedRow() >= 0;
        viewButton.setEnabled(selected);
        editButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
    }

    /** Adds a record for the account chosen in the filter, or asks for the account first. */
    public void createRecord() {
        select(actions.create(this, chosen(ownerBox)));
    }

    /** Undoes the latest record change (Ctrl+Z). */
    public void undo() {
        actions.undo(this);
    }

    /** Moves keyboard focus to the search box (Ctrl+F). */
    public void focusSearch() {
        search.focusSearch();
    }

    private void select(ActivityRecord record) {
        int row = model.rowOf(record);
        if (row >= 0) {
            table.setRowSelectionInterval(row, row);
            table.scrollRectToVisible(table.getCellRect(row, 0, true));
        }
    }

    // ================================================================ refresh

    private void refreshIfReady() {
        if (!updating) {
            refresh();
        }
    }

    private void clearSearchAndFilters() {
        search.clear();
        updating = true;
        ownerBox.setSelectedIndex(0);
        categoryBox.setSelectedIndex(0);
        dateBox.setSelectedIndex(0);
        updating = false;
        refresh();
    }

    /** The first entry of a filter means "all", which is null in the query. */
    private static String chosen(JComboBox<String> box) {
        return box.getSelectedIndex() <= 0 ? null : (String) box.getSelectedItem();
    }

    /** Fills a filter with new entries and keeps the choice if it still exists. */
    private static void fill(JComboBox<String> box, String all, List<String> names) {
        Object before = box.getSelectedItem();
        List<String> items = new ArrayList<>(names);
        items.add(0, all);
        box.removeAllItems();
        for (String item : items) {
            box.addItem(item);
        }
        box.setSelectedIndex(Math.max(0, items.indexOf(before)));
    }

    @Override
    public void refresh() {
        updating = true;
        fill(ownerBox, ALL_USERS, data.getOwners());
        fill(categoryBox, ALL_CATEGORIES, records.getCategoryNames(chosen(ownerBox)));
        updating = false;

        int total = records.countRecords();
        int accounts = data.getOwners().size();
        header.setSubtitle(total + (total == 1 ? " record" : " records") + " in " + accounts
                + (accounts == 1 ? " account" : " accounts") + " \u00B7 every change is written to the audit log");
        undoButton.setEnabled(actions.canUndo());
        undoButton.setToolTipText(actions.describeUndo());

        ActivityRecord selected = selected();
        RecordQuery query = new RecordQuery(chosen(ownerBox), chosen(categoryBox),
                (DateFilter) dateBox.getSelectedItem(), search.buildQuery(0));
        clearButton.setVisible(query.isFiltering());
        search.showDateIncomplete(false);
        QueryResult<ActivityRecord> result;
        try {
            result = records.query(query);
        } catch (ValidationException e) {
            showIncompleteDate();
            return;
        }
        model.setRows(result.rows());
        resultLabel.setText(ActivitySearchControls.describeCount(result.rows().size(), total, query.isFiltering(),
                total == 1 ? "record" : "records"));
        algorithmLabel.setText(ActivitySearchControls.describeAlgorithm(query.details(), result));
        algorithmLabel.setToolTipText(algorithmLabel.getText());
        noMatches.setText("No matching records", "Try a different search, or clear the filters.");
        tableCards.show(tableHolder, total == 0 ? "noRecords" : result.rows().isEmpty() ? "noMatches" : "table");
        select(selected);
        updateButtons();
    }

    /** An exact date search needs a whole date; until then the table is empty. */
    private void showIncompleteDate() {
        String example = LocalDate.now().toString();
        search.showDateIncomplete(true);
        model.setRows(List.of());
        resultLabel.setText("Waiting for a complete date");
        algorithmLabel.setText("Binary search by date needs a full date such as " + example + ".");
        noMatches.setText("Enter a complete date", "Type the date as YYYY-MM-DD, e.g. " + example + ".");
        tableCards.show(tableHolder, "noMatches");
        updateButtons();
    }
}
