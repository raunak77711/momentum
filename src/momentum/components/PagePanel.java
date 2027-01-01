package momentum.components;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.awt.Rectangle;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.Scrollable;
import javax.swing.SwingUtilities;

/**
 * Vertical page body placed inside a scroll pane. Sections are stacked top to bottom at
 * their preferred height and always use the full width of the viewport, so responsive
 * rows can rearrange themselves. One section may be marked as the "fill" section: it
 * receives any spare height (used for the activity table so it grows with the window).
 */
public class PagePanel extends JPanel implements Scrollable {

    private static final long serialVersionUID = 1L;
    private static final String GAP_KEY = "momentum.gapAfter";

    private Component fillSection;
    private int lastWidth = -1;

    public PagePanel() {
        setOpaque(false);
        setLayout(new StackLayout());
        setBorder(BorderFactory.createEmptyBorder(Ui.PAGE_PADDING - 4, Ui.PAGE_PADDING, Ui.PAGE_PADDING, Ui.PAGE_PADDING));
    }

    /** Adds a full-width section followed by a vertical gap. */
    public void addSection(JComponent section, int gapAfter) {
        section.putClientProperty(GAP_KEY, gapAfter);
        add(section);
    }

    /** Adds the section that grows to fill the remaining height of the window. */
    public void addFillSection(JComponent section) {
        addSection(section, 0);
        fillSection = section;
    }

    /** Wraps this page in a borderless scroll pane. */
    public JScrollPane inScrollPane() {
        return Ui.scroll(this);
    }

    @Override
    public void setBounds(int x, int y, int width, int height) {
        super.setBounds(x, y, width, height);
        if (width != lastWidth) {
            lastWidth = width;
            // heights of responsive rows depend on the width: measure again with the new width
            SwingUtilities.invokeLater(this::revalidate);
        }
    }

    private static int gapAfter(Component component) {
        Object gap = component instanceof JComponent ? ((JComponent) component).getClientProperty(GAP_KEY) : null;
        return gap instanceof Integer ? (Integer) gap : 0;
    }

    // ================================================================ Scrollable

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        return getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(Rectangle visibleRect, int orientation, int direction) {
        return 24;
    }

    @Override
    public int getScrollableBlockIncrement(Rectangle visibleRect, int orientation, int direction) {
        return Math.max(24, visibleRect.height - 48);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return true;
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        // fill the viewport when the content is short, scroll when it is taller
        return getParent() != null && getParent().getHeight() > getPreferredSize().height;
    }

    /** Top-to-bottom stack at preferred heights; the fill section takes the spare height. */
    private final class StackLayout implements LayoutManager {

        @Override
        public void addLayoutComponent(String name, Component comp) {
            // sections are kept in insertion order
        }

        @Override
        public void removeLayoutComponent(Component comp) {
            if (comp == fillSection) {
                fillSection = null;
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets insets = parent.getInsets();
            int width = 0;
            int height = 0;
            for (Component child : parent.getComponents()) {
                if (child.isVisible()) {
                    Dimension size = child.getPreferredSize();
                    width = Math.max(width, size.width);
                    height += size.height + gapAfter(child);
                }
            }
            return new Dimension(width + insets.left + insets.right, height + insets.top + insets.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return preferredLayoutSize(parent);
        }

        @Override
        public void layoutContainer(Container parent) {
            Insets insets = parent.getInsets();
            int width = parent.getWidth() - insets.left - insets.right;
            int spare = parent.getHeight() - preferredLayoutSize(parent).height;
            int y = insets.top;
            for (Component child : parent.getComponents()) {
                if (!child.isVisible()) {
                    continue;
                }
                int height = child.getPreferredSize().height;
                if (child == fillSection && spare > 0) {
                    height += spare;
                }
                child.setBounds(insets.left, y, width, height);
                y += height + gapAfter(child);
            }
        }
    }
}
