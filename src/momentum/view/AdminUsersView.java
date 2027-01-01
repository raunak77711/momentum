package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.AbstractTableModel;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.Card;
import momentum.components.Dialogs;
import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.StyledTable;
import momentum.components.Toast;
import momentum.components.Toast.Kind;
import momentum.components.Ui;
import momentum.controller.UserManagementController;
import momentum.controller.UserManagementController.AccountSort;
import momentum.model.AccountSummary;
import momentum.util.AuthorizationException;
import momentum.util.DateUtil;

/**
 * User management: every registered account with search, sorting, account information,
 * activation, deactivation and deletion. The buttons are switched off for administrator
 * accounts, and the controller refuses those operations as well.
 */
public class AdminUsersView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final transient UserManagementController users;
    private final PageHeader header = new PageHeader("Users", " ");
    private final JTextField searchField = Ui.textField("Search by name, username or user ID");
    private final JComboBox<AccountSort> sortBox = new JComboBox<>(AccountSort.values());
    private final JButton directionButton = Ui.secondaryButton("", Glyph.SORT);
    private final JLabel resultLabel = Ui.caption(" ");
    private final AccountTableModel model = new AccountTableModel();
    private final StyledTable table = new StyledTable(model);
    private final CardLayout cards = new CardLayout();
    private final JPanel holder = new JPanel(cards);
    private final JButton viewButton = Ui.secondaryButton("View details", null);
    private final JButton activeButton = Ui.secondaryButton("Deactivate", null);
    private final JButton deleteButton = Ui.dangerButton("Delete", Glyph.TRASH);
    private boolean ascending = true;

    public AdminUsersView(UserManagementController users) {
        super(new BorderLayout());
        this.users = users;
        setOpaque(false);

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(toolbar(), Ui.GAP_L);
        page.addFillSection(tableCard());
        add(page.inScrollPane(), BorderLayout.CENTER);
        installBehaviour();
    }

    // ================================================================ layout

    private JComponent toolbar() {
        Ui.setLeadingIcon(searchField, Glyph.SEARCH);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.getAccessibleContext().setAccessibleName("Search accounts");
        sortBox.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        sortBox.getAccessibleContext().setAccessibleName("Sort accounts by");
        Card card = new Card(new BorderLayout(Ui.GAP_S, 0), 14);
        card.add(searchField, BorderLayout.CENTER);
        card.add(Ui.row(FlowLayout.RIGHT, Ui.GAP_S, ActivitySearchControls.rowLabel(Glyph.SORT, "Sort"), sortBox,
                directionButton), BorderLayout.EAST);
        return card;
    }

    private JComponent tableCard() {
        table.getColumnModel().getColumn(0).setCellRenderer(StyledTable.textRenderer(true));
        table.getColumnModel().getColumn(1).setCellRenderer(StyledTable.titleRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(StyledTable.textRenderer(false));
        table.getColumnModel().getColumn(3).setCellRenderer(StyledTable.textRenderer(true));
        table.getColumnModel().getColumn(4).setCellRenderer(StyledTable.accountStateRenderer());
        table.getColumnModel().getColumn(5).setCellRenderer(StyledTable.numberRenderer());
        table.setColumnWidth(0, 84, 76);
        table.setColumnWidth(1, 220, 130);
        table.setColumnWidth(2, 130, 108);
        table.setColumnWidth(3, 130, 112);
        table.setColumnWidth(4, 130, 124);
        table.setColumnWidth(5, 110, 92);
        table.setHeaderAlignment(5, SwingConstants.RIGHT);
        table.getAccessibleContext().setAccessibleName("Accounts");

        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        holder.setOpaque(false);
        holder.add(scroll, "table");
        holder.add(new EmptyStatePanel(Glyph.SEARCH, "No matching accounts", "Try a different search.", null), "empty");
        holder.setPreferredSize(new Dimension(500, 380));

        JPanel content = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        content.add(holder, BorderLayout.CENTER);
        content.add(resultLabel, BorderLayout.SOUTH);
        return Card.titled("Accounts", Ui.row(FlowLayout.RIGHT, Ui.GAP_S, viewButton, activeButton, deleteButton),
                content);
    }

    // ================================================================ behaviour

    private void installBehaviour() {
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
        sortBox.addActionListener(e -> refresh());
        directionButton.addActionListener(e -> {
            ascending = !ascending;
            refresh();
        });
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    viewSelected();
                }
            }
        });
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "view");
        table.getInputMap(JComponent.WHEN_FOCUSED).put(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete");
        table.getActionMap().put("view", ActivitySearchControls.action(this::viewSelected));
        table.getActionMap().put("delete", ActivitySearchControls.action(this::deleteSelected));
        viewButton.addActionListener(e -> viewSelected());
        activeButton.addActionListener(e -> changeActive());
        deleteButton.addActionListener(e -> deleteSelected());
        updateButtons();
    }

    private AccountSummary selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.rows.get(row);
    }

    private void updateButtons() {
        AccountSummary account = selected();
        boolean changeable = account != null && !account.isAdmin();
        viewButton.setEnabled(account != null);
        activeButton.setEnabled(changeable);
        deleteButton.setEnabled(changeable);
        activeButton.setText(account == null || account.active() ? "Deactivate" : "Activate");
        String hint = account != null && account.isAdmin() ? "Administrator accounts cannot be changed here" : null;
        activeButton.setToolTipText(hint);
        deleteButton.setToolTipText(hint);
    }

    /** Moves keyboard focus to the search box (Ctrl+F). */
    public void focusSearch() {
        searchField.requestFocusInWindow();
        searchField.selectAll();
    }

    // ================================================================ actions

    private void viewSelected() {
        AccountSummary account = selected();
        if (account == null) {
            return;
        }
        JPanel facts = Ui.transparent(new GridBagLayout());
        String[][] lines = {
                {"User ID", "#" + account.id()},
                {"Username", "@" + account.username()},
                {"Name", account.displayName()},
                {"Role", account.role().getLabel()},
                {"Status", account.active() ? "Active" : "Deactivated"},
                {"Registered", account.createdAt().format(DateUtil.TIMESTAMP)},
                {"Activities", describeActivities(account)},
                {"Goals", account.isAdmin() ? "None" : String.valueOf(account.goalCount())},
                {"Categories", account.isAdmin() ? "None" : String.valueOf(account.categoryCount())},
        };
        for (int i = 0; i < lines.length; i++) {
            ActivityDetailsPanel.addFact(facts, i, lines[i][0], Ui.body(lines[i][1]));
        }
        Dialogs.details(this, "Account information", facts);
    }

    private static String describeActivities(AccountSummary account) {
        if (account.isAdmin()) {
            return "None (administrators keep no records)";
        }
        return account.recordsAvailable() ? account.activityCount() + " \u00B7 " + account.completedCount()
                + " completed \u00B7 " + DateUtil.formatMinutes(account.completedMinutes()) : "Could not be read";
    }

    private void changeActive() {
        AccountSummary account = selected();
        boolean activate = !account.active();
        if (!activate && !Dialogs.confirm(this, "Deactivate account?", "@" + account.username()
                + " will not be able to sign in until the account is activated again. All records are kept.",
                "Deactivate", true)) {
            return;
        }
        try {
            users.setActive(account.username(), activate);
            Toast.show(this, "@" + account.username() + (activate ? " activated" : " deactivated"), Kind.SUCCESS);
        } catch (AuthorizationException | IllegalArgumentException e) {
            Dialogs.message(this, "Account not changed", e.getMessage(), true);
        } catch (IOException e) {
            Dialogs.message(this, "Could not save", "The accounts file could not be written, so the account was not "
                    + "changed.\n\nReason: " + e.getMessage(), true);
        }
    }

    private void deleteSelected() {
        AccountSummary account = selected();
        if (account == null || account.isAdmin()) {
            return;
        }
        String owned = account.recordsAvailable() ? "its " + account.activityCount() + " activity records, "
                + account.goalCount() + " goals and " + account.categoryCount() + " categories" : "all its records";
        try {
            boolean deleted = Dialogs.prompt(this, "Delete account?", "@" + account.username() + " and " + owned
                    + " will be deleted permanently. This cannot be undone; consider a backup (System Settings) or "
                    + "deactivating the account instead.", "Type " + account.username() + " to confirm", "",
                    "Delete account", true, typed -> users.deleteAccount(account.username(), typed));
            if (deleted) {
                Toast.show(this, "@" + account.username() + " deleted", Kind.SUCCESS);
            }
        } catch (AuthorizationException e) {
            Dialogs.message(this, "Account not deleted", e.getMessage(), true);
        }
    }

    // ================================================================ refresh

    @Override
    public void refresh() {
        AccountSummary before = selected();
        AccountSort sort = (AccountSort) sortBox.getSelectedItem();
        directionButton.setText(ascending ? "Ascending" : "Descending");
        directionButton.setIcon(new LineIcon(ascending ? Glyph.ARROW_UP : Glyph.ARROW_DOWN, 16, null, 2f));

        List<AccountSummary> all = users.getAccounts();
        int administrators = 0;
        for (AccountSummary account : all) {
            if (account.isAdmin()) {
                administrators++;
            }
        }
        int ordinary = all.size() - administrators;
        header.setSubtitle(ordinary + (ordinary == 1 ? " user" : " users") + " and " + administrators
                + (administrators == 1 ? " administrator" : " administrators") + " registered on this computer");

        List<AccountSummary> rows = users.findAccounts(searchField.getText(), sort, ascending);
        model.setRows(rows);
        resultLabel.setText("Showing " + rows.size() + " of " + all.size() + " accounts \u00B7 linear search \u00B7 "
                + "merge sort by " + sort.toString().toLowerCase(Locale.ENGLISH));
        cards.show(holder, rows.isEmpty() ? "empty" : "table");
        for (int i = 0; before != null && i < rows.size(); i++) {
            if (rows.get(i).username().equals(before.username())) {
                table.setRowSelectionInterval(i, i);
            }
        }
        updateButtons();
    }

    /** One row per account. There is no password data in an AccountSummary. */
    private static final class AccountTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"User ID", "Username", "Role", "Created", "Status", "Activities"};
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
                case 0 -> String.valueOf(account.id());
                case 1 -> new StyledTable.TitleCell("@" + account.username(), false);
                case 2 -> account.role().getLabel();
                case 3 -> account.createdAt().toLocalDate().format(DateUtil.SHORT);
                case 4 -> account.active();
                default -> account.isAdmin() ? "\u2013" : account.recordsAvailable()
                        ? String.valueOf(account.activityCount()) : "Unreadable";
            };
        }
    }
}
