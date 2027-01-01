package momentum.components;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;

/**
 * Lays out its children side by side and stacks them when the window gets narrow, so
 * every screen stays readable from a small laptop up to a large monitor.
 *
 * <p>Two modes are available through the factory methods:</p>
 * <ul>
 *   <li>{@link #columns(int, int, double...)}: one row with weighted widths
 *       (e.g. 2:1), stacked vertically below a breakpoint;</li>
 *   <li>{@link #grid(int, int, int...)}: equal tiles that wrap into as many columns as
 *       fit, choosing only from the allowed column counts (e.g. 4, 2 or 1) so that
 *       rows never end up ragged.</li>
 * </ul>
 */
public final class ResponsiveLayout implements LayoutManager {

    private final int gap;
    private final int breakpoint;
    private final double[] weights;
    private final int minTileWidth;
    private final int[] allowedColumns;

    private ResponsiveLayout(int gap, int breakpoint, double[] weights, int minTileWidth, int[] allowedColumns) {
        this.gap = gap;
        this.breakpoint = breakpoint;
        this.weights = weights;
        this.minTileWidth = minTileWidth;
        this.allowedColumns = allowedColumns;
    }

    /** Weighted columns, stacked when the container is narrower than {@code breakpoint}. */
    public static ResponsiveLayout columns(int gap, int breakpoint, double... weights) {
        return new ResponsiveLayout(gap, breakpoint, weights, 0, null);
    }

    /** Equal tiles of at least {@code minTileWidth}, using one of the allowed column counts. */
    public static ResponsiveLayout grid(int gap, int minTileWidth, int... allowedColumns) {
        return new ResponsiveLayout(gap, 0, null, minTileWidth, allowedColumns);
    }

    // ================================================================ column calculation

    private int columnCount(Container parent, int width) {
        int count = visibleCount(parent);
        if (count == 0) {
            return 1;
        }
        if (allowedColumns == null) {
            return width > 0 && width < breakpoint ? 1 : count;
        }
        for (int columns : allowedColumns) {
            int needed = columns * minTileWidth + (columns - 1) * gap;
            if (columns <= count && (width <= 0 || needed <= width)) {
                return columns;
            }
        }
        return 1;
    }

    private static int visibleCount(Container parent) {
        int count = 0;
        for (Component child : parent.getComponents()) {
            if (child.isVisible()) {
                count++;
            }
        }
        return count;
    }

    private double weight(int index) {
        if (weights == null || index >= weights.length) {
            return 1;
        }
        return weights[index];
    }

    // ================================================================ LayoutManager

    @Override
    public void addLayoutComponent(String name, Component comp) {
        // children are laid out in insertion order
    }

    @Override
    public void removeLayoutComponent(Component comp) {
        // nothing is cached per component
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        return size(parent, false);
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return size(parent, true);
    }

    private Dimension size(Container parent, boolean minimum) {
        Insets insets = parent.getInsets();
        int width = parent.getWidth() - insets.left - insets.right;
        int columns = columnCount(parent, width);
        int height = 0;
        int rowHeight = 0;
        int widest = 0;
        int column = 0;
        int rows = 0;
        for (Component child : parent.getComponents()) {
            if (!child.isVisible()) {
                continue;
            }
            Dimension size = minimum ? child.getMinimumSize() : child.getPreferredSize();
            rowHeight = Math.max(rowHeight, size.height);
            widest = Math.max(widest, size.width);
            column++;
            if (column == columns) {
                height += rowHeight;
                rows++;
                rowHeight = 0;
                column = 0;
            }
        }
        if (column > 0) {
            height += rowHeight;
            rows++;
        }
        height += Math.max(0, rows - 1) * gap;
        int preferredWidth = minimum ? Math.min(widest, 320) : widest * columns + gap * (columns - 1);
        return new Dimension(preferredWidth + insets.left + insets.right, height + insets.top + insets.bottom);
    }

    @Override
    public void layoutContainer(Container parent) {
        Insets insets = parent.getInsets();
        int width = parent.getWidth() - insets.left - insets.right;
        int columns = columnCount(parent, width);
        Component[] visible = java.util.Arrays.stream(parent.getComponents())
                .filter(Component::isVisible).toArray(Component[]::new);

        int y = insets.top;
        for (int start = 0; start < visible.length; start += columns) {
            int end = Math.min(start + columns, visible.length);
            int rowHeight = 0;
            for (int i = start; i < end; i++) {
                rowHeight = Math.max(rowHeight, visible[i].getPreferredSize().height);
            }
            // share the row width between the columns of this row by weight
            double totalWeight = 0;
            for (int i = start; i < start + columns; i++) {
                totalWeight += allowedColumns == null ? weight(i - start) : 1;
            }
            int available = width - gap * (columns - 1);
            int x = insets.left;
            for (int i = start; i < end; i++) {
                double share = (allowedColumns == null ? weight(i - start) : 1) / totalWeight;
                int cellWidth = (i == start + columns - 1) ? insets.left + width - x : (int) Math.round(available * share);
                visible[i].setBounds(x, y, Math.max(0, cellWidth), rowHeight);
                x += cellWidth + gap;
            }
            y += rowHeight + gap;
        }
    }
}
