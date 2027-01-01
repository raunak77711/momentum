package momentum.components;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.function.BiConsumer;

import javax.swing.BorderFactory;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTable;
import javax.swing.ListSelectionModel;
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableCellRenderer;
import javax.swing.table.TableColumn;
import javax.swing.table.TableCellRenderer;
import javax.swing.table.TableModel;

import momentum.model.ActivityStatus;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Priority;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * JTable with the Momentum look: 40px rows, horizontal hairlines only, a quiet header,
 * a soft hover highlight and single-row selection. Renderers for text, numbers (tabular
 * digits), status and priority are provided as static factories.
 */
public class StyledTable extends JTable {

    private static final long serialVersionUID = 1L;

    private int hoverRow = -1;
    private final java.util.Map<Integer, Integer> headerAlignment = new java.util.HashMap<>();

    public StyledTable(TableModel model) {
        super(model);
        setRowHeight(40);
        setShowVerticalLines(false);
        setShowHorizontalLines(true);
        setIntercellSpacing(new java.awt.Dimension(0, 1));
        setFillsViewportHeight(true);
        setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        setFont(ThemeManager.font(13f));
        getTableHeader().setFont(ThemeManager.semibold(12f));
        getTableHeader().setReorderingAllowed(false);
        setAutoCreateRowSorter(false);
        putClientProperty("terminateEditOnFocusLost", Boolean.TRUE);

        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int row = rowAtPoint(e.getPoint());
                if (row != hoverRow) {
                    hoverRow = row;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverRow = -1;
                repaint();
            }
        };
        addMouseListener(hover);
        addMouseMotionListener(hover);
        getTableHeader().setDefaultRenderer(new AlignedHeaderRenderer(getTableHeader().getDefaultRenderer()));
    }

    /** Header text is left-aligned; number columns can be right-aligned to sit above their values. */
    public void setHeaderAlignment(int modelColumn, int alignment) {
        headerAlignment.put(modelColumn, alignment);
        getTableHeader().repaint();
    }

    /** Sets the preferred and minimum width of a column (by model index), if it is displayed. */
    public void setColumnWidth(int modelColumn, int preferred, int minimum) {
        for (int i = 0; i < getColumnModel().getColumnCount(); i++) {
            TableColumn column = getColumnModel().getColumn(i);
            if (column.getModelIndex() == modelColumn) {
                column.setMinWidth(minimum);
                column.setPreferredWidth(preferred);
            }
        }
    }

    /** Wraps the look-and-feel header renderer and applies the per-column alignment. */
    private final class AlignedHeaderRenderer implements TableCellRenderer {
        private final TableCellRenderer base;

        AlignedHeaderRenderer(TableCellRenderer base) {
            this.base = base;
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected, boolean focus,
                                                       int row, int column) {
            Component component = base.getTableCellRendererComponent(table, value, selected, focus, row, column);
            if (component instanceof JLabel label) {
                int model = column < 0 ? column : table.convertColumnIndexToModel(column);
                label.setHorizontalAlignment(headerAlignment.getOrDefault(model, SwingConstants.LEFT));
            }
            return component;
        }
    }

    /** Paints the hover background for unselected rows. */
    @Override
    public Component prepareRenderer(TableCellRenderer renderer, int row, int column) {
        Component component = super.prepareRenderer(renderer, row, column);
        if (!isRowSelected(row)) {
            component.setBackground(row == hoverRow ? ThemeManager.color(Token.SURFACE) : getBackground());
        }
        return component;
    }

    // ================================================================ renderers

    /** Plain text, optionally grey and with left padding. */
    public static DefaultTableCellRenderer textRenderer(boolean muted) {
        DefaultTableCellRenderer renderer = new DefaultTableCellRenderer() {
            private static final long serialVersionUID = 1L;

            @Override
            public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                           boolean focus, int row, int column) {
                super.getTableCellRendererComponent(table, value, selected, false, row, column);
                setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 10));
                setForeground(ThemeManager.color(muted ? Token.TEXT_SECONDARY : Token.TEXT_PRIMARY));
                return this;
            }
        };
        return renderer;
    }

    /** Right-aligned numbers drawn with tabular digits so the column lines up. */
    public static TableCellRenderer numberRenderer() {
        return new NumberRenderer();
    }

    /** Title with an optional "Sample" tag (value: {@link TitleCell}). */
    public static TableCellRenderer titleRenderer() {
        return new TitleRenderer();
    }

    /** Status pill (value: ActivityStatus). */
    public static TableCellRenderer statusRenderer() {
        return new BadgeRenderer((badge, value) -> badge.setStatus((ActivityStatus) value));
    }

    /** Priority pill (value: Priority). */
    public static TableCellRenderer priorityRenderer() {
        return new BadgeRenderer((badge, value) -> badge.setPriority((Priority) value));
    }

    /** Account state pill (value: Boolean, true = active). */
    public static TableCellRenderer accountStateRenderer() {
        return new BadgeRenderer((badge, value) -> badge.setAccountActive((Boolean) value));
    }

    /** Outcome pill of an audit entry (value: Outcome). */
    public static TableCellRenderer outcomeRenderer() {
        return new BadgeRenderer((badge, value) -> badge.setOutcome((Outcome) value));
    }

    /** Value object for the title column. */
    public record TitleCell(String title, boolean sample) {
        @Override
        public String toString() {
            return title;
        }
    }

    private static final class NumberRenderer extends DefaultTableCellRenderer {
        private static final long serialVersionUID = 1L;

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            super.getTableCellRendererComponent(table, value, selected, false, row, column);
            setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 16));
            setHorizontalAlignment(SwingConstants.RIGHT);
            setForeground(ThemeManager.textPrimary());
            return this;
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setColor(getBackground());
            g2.fillRect(0, 0, getWidth(), getHeight());
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setFont(getFont());
            g2.setColor(getForeground());
            String text = getText() == null ? "" : getText();
            int width = TabularNumbers.stringWidth(g2.getFontMetrics(), text);
            int x = getWidth() - getInsets().right - width;
            int y = (getHeight() + g2.getFontMetrics().getAscent()) / 2 - 2;
            TabularNumbers.draw(g2, text, x, y);
            g2.dispose();
        }
    }

    private static final class TitleRenderer extends JPanel implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final JLabel title = new JLabel();
        private final JLabel tag = Ui.tag("Sample");

        TitleRenderer() {
            super(new BorderLayout(8, 0));
            setBorder(BorderFactory.createEmptyBorder(0, 14, 0, 8));
            title.setFont(ThemeManager.semibold(13f));
            JPanel tagHolder = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 11));
            tagHolder.setOpaque(false);
            tagHolder.add(tag);
            add(title, BorderLayout.CENTER);
            add(tagHolder, BorderLayout.EAST);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            TitleCell cell = (TitleCell) value;
            title.setText(cell.title());
            title.setForeground(ThemeManager.textPrimary());
            tag.getParent().setVisible(cell.sample());
            setBackground(selected ? table.getSelectionBackground() : table.getBackground());
            setToolTipText(cell.sample() ? cell.title() + " (sample record)" : cell.title());
            return this;
        }
    }

    private static final class BadgeRenderer extends JPanel implements TableCellRenderer {
        private static final long serialVersionUID = 1L;
        private final StatusBadge badge = new StatusBadge();
        private final transient BiConsumer<StatusBadge, Object> show;

        BadgeRenderer(BiConsumer<StatusBadge, Object> show) {
            super(new FlowLayout(FlowLayout.LEFT, 10, 9));
            this.show = show;
            add(badge);
        }

        @Override
        public Component getTableCellRendererComponent(JTable table, Object value, boolean selected,
                                                       boolean focus, int row, int column) {
            show.accept(badge, value);
            setBackground(selected ? table.getSelectionBackground() : table.getBackground());
            return this;
        }
    }
}
