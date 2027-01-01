package momentum.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.time.LocalDate;
import java.util.List;
import java.util.Locale;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.Timer;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.SegmentedControl;
import momentum.components.StyledTable;
import momentum.components.Ui;
import momentum.controller.ActivityQuery;
import momentum.controller.ActivityQuery.SearchMode;
import momentum.controller.QueryResult;
import momentum.model.ActivityStatus;
import momentum.util.DateUtil;
import momentum.util.SearchUtil.ExactField;
import momentum.util.SearchUtil.PartialField;
import momentum.util.SortUtil.SortField;
import momentum.util.ThemeManager.Token;

/**
 * The search box, the exact/contains switch, the status filter and the sort controls. They
 * are shared by the user's Activities page and the Admin Console's Activity Records page, so
 * both build the same {@link ActivityQuery}. The page adds its own filters and is told
 * through {@code onChange} when the table has to be filled again.
 */
final class ActivitySearchControls {

    private static final String ALL_STATUSES = "All statuses";

    private final Runnable onChange;
    private final JTextField searchField = Ui.textField("");
    private final SegmentedControl<SearchMode> modeControl =
            new SegmentedControl<>(List.of(SearchMode.PARTIAL, SearchMode.EXACT));
    private final JComboBox<Object> fieldBox = new JComboBox<>();
    private final JComboBox<String> statusBox = new JComboBox<>();
    private final JComboBox<SortField> sortBox = new JComboBox<>(SortField.values());
    private final JButton directionButton = Ui.secondaryButton("", Glyph.SORT);
    private final Timer searchTimer;
    private boolean ascending;
    private boolean updating;

    /**
     * @param searchName accessible name and placeholder of the search box, e.g. "Search activities"
     * @param onChange   called when the search, the status or the order has changed
     */
    ActivitySearchControls(String searchName, Runnable onChange) {
        this.onChange = onChange;
        searchTimer = new Timer(180, e -> onChange.run()); // waits until the user stops typing
        searchTimer.setRepeats(false);

        Ui.setLeadingIcon(searchField, Glyph.SEARCH);
        searchField.putClientProperty(FlatClientProperties.TEXT_FIELD_SHOW_CLEAR_BUTTON, true);
        searchField.getAccessibleContext().setAccessibleName(searchName);
        searchField.setToolTipText(searchName + " (Ctrl+F)");
        for (JComboBox<?> box : List.of(fieldBox, statusBox, sortBox)) {
            box.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        }
        fieldBox.getAccessibleContext().setAccessibleName("Search in");
        statusBox.getAccessibleContext().setAccessibleName("Filter by status");
        sortBox.getAccessibleContext().setAccessibleName("Sort by");
        modeControl.setToolTipText("Contains: linear search for partial matches. Exact match: binary search.");
        statusBox.setPrototypeDisplayValue(ALL_STATUSES); // a fixed width keeps the toolbar steady

        modeControl.setSelected(SearchMode.PARTIAL);
        fillFieldBox();
        statusBox.addItem(ALL_STATUSES);
        for (ActivityStatus status : ActivityStatus.values()) {
            statusBox.addItem(status.getLabel());
        }
        sortBox.setSelectedItem(SortField.DATE);
        updateDirectionButton();
        installListeners();
    }

    private void installListeners() {
        searchField.getDocument().addDocumentListener(new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                searchTimer.restart();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                searchTimer.restart();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                searchTimer.restart();
            }
        });
        searchField.addActionListener(e -> onChange.run());
        searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "clearSearch");
        searchField.getActionMap().put("clearSearch", action(() -> searchField.setText("")));

        modeControl.addSelectionListener(mode -> {
            fillFieldBox();
            onChange.run();
        });
        fieldBox.addActionListener(e -> changed());
        statusBox.addActionListener(e -> changed());
        sortBox.addActionListener(e -> {
            updateDirectionButton();
            changed();
        });
        directionButton.addActionListener(e -> {
            ascending = !ascending;
            updateDirectionButton();
            onChange.run();
        });
    }

    /** Lets the Down key move from the search box to the first row of the table. */
    void moveDownTo(StyledTable table) {
        searchField.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, 0), "toTable");
        searchField.getActionMap().put("toTable", action(() -> {
            if (table.getRowCount() > 0) {
                table.requestFocusInWindow();
                if (table.getSelectedRow() < 0) {
                    table.setRowSelectionInterval(0, 0);
                }
            }
        }));
    }

    // ================================================================ layout

    /** Search box with the mode switch and the field to search in. */
    JComponent searchRow() {
        JPanel row = Ui.transparent(new BorderLayout(Ui.GAP_S, 0));
        row.add(searchField, BorderLayout.CENTER);
        row.add(Ui.row(FlowLayout.LEFT, Ui.GAP_S, modeControl, fieldBox), BorderLayout.EAST);
        return row;
    }

    JComboBox<String> getStatusBox() {
        return statusBox;
    }

    /** "Sort" with the sort field and the direction. */
    JComponent sortRow() {
        JPanel row = Ui.row(FlowLayout.LEFT, Ui.GAP_S, rowLabel(Glyph.SORT, "Sort"), sortBox, directionButton);
        row.setBorder(BorderFactory.createEmptyBorder(0, -Ui.GAP_S, 0, 0));
        return row;
    }

    /** Small label with an icon at the start of a toolbar row. */
    static JLabel rowLabel(Glyph glyph, String text) {
        JLabel label = Ui.muted(text);
        label.setIcon(new LineIcon(glyph, 15, Token.TEXT_SECONDARY));
        label.setIconTextGap(6);
        label.setBorder(BorderFactory.createEmptyBorder(0, Ui.GAP_S, 0, 2));
        return label;
    }

    static AbstractAction action(Runnable runnable) {
        return new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                runnable.run();
            }
        };
    }

    // ================================================================ state

    private void changed() {
        if (!updating) {
            updatePlaceholder();
            onChange.run();
        }
    }

    private void fillFieldBox() {
        updating = true;
        fieldBox.removeAllItems();
        if (modeControl.getSelected() == SearchMode.EXACT) {
            for (ExactField field : ExactField.values()) {
                fieldBox.addItem(field);
            }
        } else {
            for (PartialField field : PartialField.values()) {
                fieldBox.addItem(field);
            }
        }
        updating = false;
        updatePlaceholder();
    }

    private void updatePlaceholder() {
        Object field = fieldBox.getSelectedItem();
        String placeholder;
        if (field == ExactField.TITLE) {
            placeholder = "Exact title, e.g. Morning run";
        } else if (field == ExactField.DATE) {
            placeholder = "Exact date, YYYY-MM-DD";
        } else if (field == PartialField.DATE) {
            placeholder = "Part of a date, e.g. 2026-12";
        } else {
            placeholder = searchField.getAccessibleContext().getAccessibleName();
        }
        searchField.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        searchField.repaint();
    }

    private void updateDirectionButton() {
        SortField field = (SortField) sortBox.getSelectedItem();
        String text = switch (field == null ? SortField.DATE : field) {
            case DATE -> ascending ? "Oldest first" : "Newest first";
            case DURATION -> ascending ? "Shortest first" : "Longest first";
            case PRIORITY -> ascending ? "Low to high" : "High to low";
        };
        directionButton.setText(text);
        directionButton.setIcon(new LineIcon(ascending ? Glyph.ARROW_UP : Glyph.ARROW_DOWN, 16, null, 2f));
        directionButton.setToolTipText("Sort direction: " + (ascending ? "ascending" : "descending")
                + " (click to reverse)");
    }

    /** Empties the search box and shows every status; does not call {@code onChange}. */
    void clear() {
        updating = true;
        searchField.setText("");
        statusBox.setSelectedIndex(0);
        updating = false;
        searchTimer.stop();
    }

    /** Sets up an exact search for the activities completed on one day; does not call {@code onChange}. */
    void searchCompletedOn(LocalDate date) {
        modeControl.setSelected(SearchMode.EXACT);
        fillFieldBox();
        updating = true;
        fieldBox.setSelectedItem(ExactField.DATE);
        statusBox.setSelectedItem(ActivityStatus.COMPLETED.getLabel());
        searchField.setText(date.format(DateUtil.ISO));
        updating = false;
        updatePlaceholder();
        searchTimer.stop();
    }

    void focusSearch() {
        searchField.requestFocusInWindow();
        searchField.selectAll();
    }

    /** Yellow outline while the typed date is still incomplete. */
    void showDateIncomplete(boolean incomplete) {
        searchField.putClientProperty(FlatClientProperties.OUTLINE,
                incomplete ? FlatClientProperties.OUTLINE_WARNING : null);
    }

    /** What the controls ask for now; also cancels a search that was waiting for the timer. */
    ActivityQuery buildQuery(int categoryId) {
        searchTimer.stop();
        Object field = fieldBox.getSelectedItem();
        ExactField exactField = field instanceof ExactField ? (ExactField) field : ExactField.TITLE;
        PartialField partialField = field instanceof PartialField ? (PartialField) field : PartialField.ALL;
        int statusIndex = statusBox.getSelectedIndex();
        ActivityStatus status = statusIndex <= 0 ? null : ActivityStatus.values()[statusIndex - 1];
        SortField sort = (SortField) sortBox.getSelectedItem();
        return new ActivityQuery(searchField.getText(), modeControl.getSelected(), exactField, partialField,
                categoryId, status, sort == null ? SortField.DATE : sort, ascending);
    }

    // ================================================================ texts about the result

    /** Places the text of {@link #describeAlgorithm} at the right; if space is short, only its end is cut off. */
    static JComponent algorithmLine(JLabel label) {
        label.setMinimumSize(new Dimension(0, label.getPreferredSize().height));
        JPanel line = Ui.transparent(null);
        line.setLayout(new BoxLayout(line, BoxLayout.X_AXIS));
        line.add(Box.createHorizontalGlue());
        line.add(label);
        return line;
    }

    /** For the noun "records": "Showing 3 of 24 records" or "Showing all 24 records". */
    static String describeCount(int shown, int total, boolean filtering, String noun) {
        return (filtering ? "Showing " + shown + " of " : "Showing all ") + total + " " + noun;
    }

    /** Explains which algorithms produced the current table and how long they took. */
    static String describeAlgorithm(ActivityQuery query, QueryResult<?> result) {
        String sortText = "Merge sort by " + query.sortField().toString().toLowerCase(Locale.ENGLISH)
                + (query.ascending() ? " (ascending)" : " (descending)") + " " + millis(result.sortNanos());
        if (result.algorithm() == null) {
            return sortText;
        }
        if (query.mode() == SearchMode.EXACT) {
            // binary search needs sorted data, so the list is first merge sorted by the searched field
            return "Binary search for " + query.exactField().toString().toLowerCase(Locale.ENGLISH) + ": merge sort "
                    + millis(result.preprocessNanos()) + " + search " + millis(result.searchNanos())
                    + "  \u00B7  " + sortText;
        }
        return "Linear search in " + query.partialField().toString().toLowerCase(Locale.ENGLISH)
                + " " + millis(result.searchNanos()) + "  \u00B7  " + sortText;
    }

    private static String millis(long nanos) {
        return String.format(Locale.ENGLISH, "%.3f ms", nanos / 1_000_000.0);
    }
}
