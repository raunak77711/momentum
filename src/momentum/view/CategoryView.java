package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.DefaultTableCellRenderer;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.Card;
import momentum.components.Dialogs;
import momentum.components.EmptyStatePanel;
import momentum.components.FormField;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.ResponsiveLayout;
import momentum.components.StyledTable;
import momentum.components.Toast;
import momentum.components.Toast.Kind;
import momentum.components.Ui;
import momentum.controller.CategoryController;
import momentum.model.CategoryStat;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Category management: create, rename and delete categories, with the number of
 * activities in each. Duplicate names are rejected by the controller, which checks a
 * HashSet of normalised names (trimmed, single spaces, lower case).
 */
public class CategoryView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final transient CategoryController controller;
    private final String subtitlePrefix;
    private final PageHeader header = new PageHeader("Categories", " ");
    private final CategoryTableModel model = new CategoryTableModel();
    private final StyledTable table = new StyledTable(model);
    private final CardLayout cards = new CardLayout();
    private final JPanel holder = new JPanel(cards);
    private final JButton renameButton = Ui.iconButton(Glyph.EDIT, "Rename (F2)");
    private final JButton deleteButton = Ui.iconButton(Glyph.TRASH, "Delete (Delete)");

    public CategoryView(CategoryController controller) {
        this(controller, null, null);
    }

    /**
     * The same page for one account in the Admin Console.
     *
     * @param owner  the account, shown in the subtitle, or null for the user's own categories
     * @param picker control for choosing another account, placed before "New category", or null
     */
    CategoryView(CategoryController controller, String owner, JComponent picker) {
        super(new BorderLayout());
        this.controller = controller;
        this.subtitlePrefix = owner == null ? "" : owner + " \u00B7 ";
        setOpaque(false);

        JButton add = Ui.primaryButton("New category", Glyph.PLUS);
        add.addActionListener(e -> addCategory());
        if (picker != null) {
            header.addAction(picker);
        }
        header.addAction(add);

        configureTable();
        JScrollPane scroll = new JScrollPane(table);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        holder.setOpaque(false);
        holder.add(scroll, "table");
        JButton addFirst = Ui.secondaryButton("New category", Glyph.PLUS);
        addFirst.addActionListener(e -> addCategory());
        holder.add(new EmptyStatePanel(Glyph.CATEGORIES, "No categories",
                "Create a category before adding activities.", addFirst), "empty");
        holder.setPreferredSize(new java.awt.Dimension(500, 380));

        Card tableCard = Card.titled("All categories", Ui.row(FlowLayout.RIGHT, 2, renameButton, deleteButton), holder);

        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 820, 2, 1));
        row.setOpaque(false);
        row.add(tableCard);
        row.add(rulesCard());

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(row, 0);
        add(page.inScrollPane(), BorderLayout.CENTER);
    }

    private JComponent rulesCard() {
        JComponent rules = Ui.column(Ui.GAP_L,
                rule("Unique names", "Names are compared ignoring capital letters and extra spaces, "
                        + "so \u201Cfitness\u201D and \u201C Fitness \u201D are the same category."),
                rule("Renaming", "Renaming keeps every activity in the category. Changing only the "
                        + "capital letters is allowed."),
                rule("Deleting", "An empty category can be deleted straight away. If activities use it, "
                        + "move them to another category first, in one step."));
        return Card.titled("How categories work", null, Ui.top(rules));
    }

    private static JComponent rule(String title, String text) {
        JPanel panel = Ui.transparent(new BorderLayout(0, 4));
        panel.add(Ui.subheading(title), BorderLayout.NORTH);
        panel.add(Ui.paragraph(text, 12.5f, Token.TEXT_SECONDARY), BorderLayout.CENTER);
        return panel;
    }

    private void configureTable() {
        table.getColumnModel().getColumn(0).setPreferredWidth(260);
        table.getColumnModel().getColumn(0).setCellRenderer(nameRenderer());
        table.getColumnModel().getColumn(1).setCellRenderer(StyledTable.numberRenderer());
        table.getColumnModel().getColumn(2).setCellRenderer(StyledTable.numberRenderer());
        table.setHeaderAlignment(1, SwingConstants.RIGHT);
        table.setHeaderAlignment(2, SwingConstants.RIGHT);
        table.getAccessibleContext().setAccessibleName("Categories");
        table.getSelectionModel().addListSelectionListener(e -> updateButtons());
        table.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                if (e.getClickCount() == 2) {
                    renameSelected();
                }
            }
        });
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "rename", this::renameSelected);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0), "rename", this::renameSelected);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "delete", this::deleteSelected);
        renameButton.addActionListener(e -> renameSelected());
        deleteButton.addActionListener(e -> deleteSelected());
        updateButtons();
    }

    private static DefaultTableCellRenderer nameRenderer() {
        return new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public java.awt.Component getTableCellRendererComponent(javax.swing.JTable t, Object value,
                                                                    boolean isSelected, boolean focus, int row, int col) {
                super.getTableCellRendererComponent(t, value, isSelected, false, row, col);
                setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 10));
                setFont(ThemeManager.semibold(13f));
                setForeground(ThemeManager.textPrimary());
                return this;
            }
        };
    }

    private void bind(KeyStroke key, String name, Runnable runnable) {
        table.getInputMap(JComponent.WHEN_FOCUSED).put(key, name);
        table.getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                runnable.run();
            }
        });
    }

    private void updateButtons() {
        boolean selected = table.getSelectedRow() >= 0;
        renameButton.setEnabled(selected);
        deleteButton.setEnabled(selected);
    }

    private CategoryStat selected() {
        int row = table.getSelectedRow();
        return row < 0 ? null : model.rows.get(row);
    }

    // ================================================================ actions

    private void addCategory() {
        String[] created = {null};
        boolean added = Dialogs.prompt(this, "New category", "Category name", "", "Create",
                value -> created[0] = controller.addCategory(value).getName());
        if (added) {
            Toast.show(this, "Category \u201C" + created[0] + "\u201D created", Kind.SUCCESS);
            selectByName(created[0]);
        }
    }

    private void renameSelected() {
        CategoryStat category = selected();
        if (category == null) {
            return;
        }
        boolean renamed = Dialogs.prompt(this, "Rename category", "Category name", category.name(), "Save",
                value -> controller.renameCategory(category.categoryId(), value));
        if (renamed) {
            Toast.show(this, "Category renamed", Kind.SUCCESS);
            selectById(category.categoryId());
        }
    }

    private void deleteSelected() {
        CategoryStat category = selected();
        if (category == null) {
            return;
        }
        try {
            if (category.activityCount() == 0) {
                if (Dialogs.confirm(this, "Delete category?", "\u201C" + category.name()
                        + "\u201D has no activities and will be deleted.", "Delete", true)) {
                    controller.deleteCategory(category.categoryId());
                    Toast.show(this, "Category deleted", Kind.SUCCESS);
                }
            } else {
                moveAndDelete(category);
            }
        } catch (IllegalArgumentException e) {
            Dialogs.message(this, "Category not deleted", e.getMessage(), true);
        } catch (IOException e) {
            saveFailed(e);
        }
    }

    /** Dialog for a category that is in use: choose where its activities go, then delete. */
    private void moveAndDelete(CategoryStat category) {
        List<Choice> targets = new ArrayList<>();
        for (CategoryStat other : model.rows) {
            if (other.categoryId() != category.categoryId()) {
                targets.add(new Choice(other.categoryId(), other.name()));
            }
        }
        if (targets.isEmpty()) {
            Dialogs.message(this, "Category in use", "\u201C" + category.name() + "\u201D is used by "
                    + countText(category.activityCount()) + ". Create another category to move them to, "
                    + "then delete this one.", true);
            return;
        }
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(this), "Category in use",
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        JComboBox<Choice> targetBox = new JComboBox<>(targets.toArray(new Choice[0]));
        targetBox.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        JPanel content = new JPanel(new BorderLayout(0, 18));
        content.setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));
        JLabel heading = Ui.heading("Move activities, then delete");
        content.add(heading, BorderLayout.NORTH);
        JComponent text = Ui.paragraph("\u201C" + category.name() + "\u201D is used by "
                + countText(category.activityCount()) + ". Choose a category to move them to. "
                + "The empty category is then deleted.", 13f, Token.TEXT_SECONDARY);
        content.add(Ui.column(Ui.GAP_L, text, new FormField("Move activities to", targetBox, null)),
                BorderLayout.CENTER);
        JButton cancel = Ui.secondaryButton("Cancel", null);
        JButton move = Ui.dangerButton("Move and delete", null);
        cancel.addActionListener(e -> dialog.dispose());
        move.addActionListener(e -> {
            Choice target = (Choice) targetBox.getSelectedItem();
            try {
                int moved = controller.moveActivitiesAndDelete(category.categoryId(), target.id());
                dialog.dispose();
                Toast.show(this, "Moved " + countText(moved) + " to \u201C" + target.label()
                        + "\u201D and deleted \u201C" + category.name() + "\u201D", Kind.SUCCESS);
            } catch (IllegalArgumentException ex) {
                Dialogs.message(dialog, "Not deleted", ex.getMessage(), true);
            } catch (IOException ex) {
                saveFailed(ex);
            }
        });
        content.add(Ui.row(FlowLayout.RIGHT, Ui.GAP_S, cancel, move), BorderLayout.SOUTH);
        dialog.setContentPane(content);
        dialog.getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        dialog.getRootPane().getActionMap().put("close", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dialog.dispose();
            }
        });
        dialog.pack();
        dialog.setSize(440, dialog.getHeight());
        dialog.setLocationRelativeTo(dialog.getOwner());
        dialog.setVisible(true);
    }

    private static String countText(int count) {
        return count + (count == 1 ? " activity" : " activities");
    }

    private void saveFailed(IOException e) {
        Dialogs.message(this, "Could not save",
                "Momentum could not write to its data folder, so the change was not applied.\n\nReason: "
                        + e.getMessage(), true);
    }

    private void selectById(int id) {
        for (int i = 0; i < model.rows.size(); i++) {
            if (model.rows.get(i).categoryId() == id) {
                table.setRowSelectionInterval(i, i);
                table.scrollRectToVisible(table.getCellRect(i, 0, true));
                return;
            }
        }
    }

    private void selectByName(String name) {
        for (int i = 0; i < model.rows.size(); i++) {
            if (model.rows.get(i).name().equals(name)) {
                selectById(model.rows.get(i).categoryId());
                return;
            }
        }
    }

    // ================================================================ refresh

    @Override
    public void refresh() {
        CategoryStat selected = selected();
        List<CategoryStat> usage = controller.getCategoryUsage();
        int used = 0;
        for (CategoryStat stat : usage) {
            if (stat.activityCount() > 0) {
                used++;
            }
        }
        header.setSubtitle(subtitlePrefix + usage.size() + (usage.size() == 1 ? " category" : " categories")
                + " \u00B7 " + used + " in use"
                + (subtitlePrefix.isEmpty() ? " \u00B7 names are unique, ignoring case and extra spaces" : ""));
        model.setRows(usage);
        cards.show(holder, usage.isEmpty() ? "empty" : "table");
        if (selected != null) {
            selectById(selected.categoryId());
        }
        updateButtons();
    }

    /** Name, number of activities and completed time per category. */
    private static final class CategoryTableModel extends AbstractTableModel {
        private static final long serialVersionUID = 1L;
        private static final String[] COLUMNS = {"Name", "Activities", "Completed time"};
        private transient List<CategoryStat> rows = new ArrayList<>();

        void setRows(List<CategoryStat> newRows) {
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
            CategoryStat stat = rows.get(row);
            return switch (column) {
                case 0 -> stat.name();
                case 1 -> String.valueOf(stat.activityCount());
                default -> DateUtil.formatMinutes(stat.completedMinutes());
            };
        }
    }
}
