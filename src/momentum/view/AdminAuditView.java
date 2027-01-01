package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.Card;
import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.StyledTable;
import momentum.components.Ui;
import momentum.controller.AuditController;
import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/** Audit log: who did what in the Admin Console, newest first, with search and two filters. Read-only. */
public class AdminAuditView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final String ALL_ACTIONS = "All actions";
    private static final String ALL_OUTCOMES = "All outcomes";

    private final transient AuditController audit;
    private final PageHeader header = new PageHeader("Audit Logs", " ");
    private final JTextField searchField = Ui.textField("Administrator, item or date");
    private final JComboBox<Object> actionBox = new JComboBox<>();
    private final JComboBox<Object> outcomeBox = new JComboBox<>();
    private final JLabel problemLabel = Ui.label(" ", ThemeManager.font(12.5f), Token.DANGER_TEXT);
    private final JLabel resultLabel = Ui.caption(" ");
    private final AuditTableModel model = new AuditTableModel();
    private final StyledTable table = new StyledTable(model);
    private final CardLayout cards = new CardLayout();
    private final JPanel holder = new JPanel(cards);

    public AdminAuditView(AuditController audit) {
        super(new BorderLayout());
        this.audit = audit;
        setOpaque(false);
        problemLabel.setIcon(new LineIcon(Glyph.ALERT, 15, Token.DANGER_TEXT));
        problemLabel.setIconTextGap(8);
        problemLabel.setBorder(BorderFactory.createEmptyBorder(0, 4, Ui.GAP_M, 4));
        problemLabel.setVisible(false);

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(problemLabel, 0);
        page.addSection(toolbar(), Ui.GAP_L);
        page.addFillSection(tableCard());
        add(page.inScrollPane(), BorderLayout.CENTER);
    }

    private JComponent toolbar() {
        Ui.setLeadingIcon(searchField, Glyph.SEARCH);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.getAccessibleContext().setAccessibleName("Search the audit log");
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                refresh();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                refresh();
            }
        });
        actionBox.addItem(ALL_ACTIONS);
        for (Action action : Action.values()) {
            actionBox.addItem(action);
        }
        outcomeBox.addItem(ALL_OUTCOMES);
        for (Outcome outcome : Outcome.values()) {
            outcomeBox.addItem(outcome);
        }
        actionBox.setMaximumRowCount(Action.values().length + 1);
        actionBox.getAccessibleContext().setAccessibleName("Filter by action");
        outcomeBox.getAccessibleContext().setAccessibleName("Filter by outcome");
        for (JComboBox<?> box : List.of(actionBox, outcomeBox)) {
            box.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
            box.addActionListener(e -> refresh());
        }
        Card card = new Card(new BorderLayout(Ui.GAP_S, 0), 14);
        card.add(searchField, BorderLayout.CENTER);
        card.add(Ui.row(FlowLayout.RIGHT, Ui.GAP_S, ActivitySearchControls.rowLabel(Glyph.FILTER, "Filter"), actionBox,
                outcomeBox), BorderLayout.EAST);
        return card;
    }

    private JComponent tableCard() {
        table.getColumnModel().getColumn(0).setCellRenderer(StyledTable.textRenderer(true));
        table.getColumnModel().getColumn(1).setCellRenderer(StyledTable.textRenderer(false));
        table.getColumnModel().getColumn(2).setCellRenderer(StyledTable.titleRenderer());
        table.getColumnModel().getColumn(3).setCellRenderer(StyledTable.textRenderer(false));
        table.getColumnModel().getColumn(4).setCellRenderer(StyledTable.outcomeRenderer());
        table.setColumnWidth(0, 160, 150);
        table.setColumnWidth(1, 140, 110);
        table.setColumnWidth(2, 200, 160);
        table.setColumnWidth(3, 200, 120);
        table.setColumnWidth(4, 110, 104);
        table.getAccessibleContext().setAccessibleName("Audit log");
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        holder.setOpaque(false);
        holder.add(scroll, "table");
        JButton clear = Ui.secondaryButton("Clear search and filters", Glyph.CLOSE);
        clear.addActionListener(e -> {
            searchField.setText("");
            actionBox.setSelectedIndex(0);
            outcomeBox.setSelectedIndex(0);
        });
        holder.add(new EmptyStatePanel(Glyph.LOG, "No matching entries", "Try a different search or filter.", clear),
                "empty");
        holder.setPreferredSize(new Dimension(500, 380));

        JPanel content = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        content.add(holder, BorderLayout.CENTER);
        content.add(resultLabel, BorderLayout.SOUTH);
        return Card.titled("Administrative operations", null, content);
    }

    /** Moves keyboard focus to the search box (Ctrl+F). */
    public void focusSearch() {
        searchField.requestFocusInWindow();
        searchField.selectAll();
    }

    @Override
    public void refresh() {
        Action action = actionBox.getSelectedItem() instanceof Action chosen ? chosen : null;
        Outcome outcome = outcomeBox.getSelectedItem() instanceof Outcome chosen ? chosen : null;
        List<AuditEntry> rows = new ArrayList<>();
        String problem;
        try {
            rows = audit.find(searchField.getText(), action, outcome);
            int total = audit.countEntries();
            header.setSubtitle(total + (total == 1 ? " entry" : " entries")
                    + " \u00B7 passwords and personal details are never recorded");
            resultLabel.setText("Showing " + rows.size() + " of " + total + ", newest first");
            problem = audit.getProblem();
        } catch (IOException e) {
            problem = "The audit log could not be read: " + e.getMessage();
        }
        problemLabel.setVisible(problem != null);
        problemLabel.setText(problem);
        model.setRows(rows);
        cards.show(holder, rows.isEmpty() ? "empty" : "table");
    }

    /** One row per audit entry. */
    private static final class AuditTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"Time", "Administrator", "Action", "Affected item",
                "Outcome"};
        private transient List<AuditEntry> rows = new ArrayList<>();

        void setRows(List<AuditEntry> newRows) {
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
            AuditEntry entry = rows.get(row);
            return switch (column) {
                case 0 -> entry.timestamp().format(DateUtil.TIMESTAMP);
                case 1 -> entry.administrator();
                case 2 -> new StyledTable.TitleCell(entry.action().toString(), false);
                case 3 -> entry.target();
                default -> entry.outcome();
            };
        }
    }
}
