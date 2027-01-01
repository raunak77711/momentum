package momentum.components;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;

import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;
import javax.swing.ToolTipManager;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Base class for the Java2D charts. It takes care of anti-aliasing, padding, the empty
 * state and hover tooltips: subclasses only draw their marks and register a hit area
 * (shape + tooltip text) for each one.
 */
public abstract class ChartPanel extends PaintedComponent {

    private static final long serialVersionUID = 1L;

    /** A region of the chart that shows a tooltip and highlights on hover. */
    protected record HitArea(Shape shape, String tooltip, int index) {
    }

    private final List<HitArea> hitAreas = new ArrayList<>();
    private String emptyMessage = "No data yet.";
    private int hoverIndex = -1;
    private final int preferredHeight;

    protected ChartPanel(int preferredHeight) {
        super(AccessibleRole.CANVAS);
        this.preferredHeight = preferredHeight;
        setOpaque(false);
        ToolTipManager.sharedInstance().registerComponent(this);
        MouseAdapter hover = new MouseAdapter() {
            @Override
            public void mouseMoved(MouseEvent e) {
                int index = indexAt(e.getPoint());
                if (index != hoverIndex) {
                    hoverIndex = index;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hoverIndex = -1;
                repaint();
            }
        };
        addMouseListener(hover);
        addMouseMotionListener(hover);
    }

    public void setEmptyMessage(String emptyMessage) {
        this.emptyMessage = emptyMessage;
    }

    /** Index of the mark under the mouse, or -1. */
    protected int getHoverIndex() {
        return hoverIndex;
    }

    /** Called by subclasses while painting. */
    protected void addHitArea(Shape shape, String tooltip, int index) {
        hitAreas.add(new HitArea(shape, tooltip, index));
    }

    /** Index of the mark whose hit area contains the point, or -1 (the last one painted wins). */
    protected int indexAt(Point point) {
        int index = -1;
        for (HitArea area : hitAreas) {
            if (area.shape().contains(point)) {
                index = area.index();
            }
        }
        return index;
    }

    /** True when there is nothing to plot. */
    protected abstract boolean isEmpty();

    /** Draws the chart inside the given area (padding already removed). */
    protected abstract void paintChart(Graphics2D g, Rectangle area);

    @Override
    public String getToolTipText(MouseEvent event) {
        for (HitArea area : hitAreas) {
            if (area.shape().contains(event.getPoint())) {
                return area.tooltip();
            }
        }
        return null;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(320, preferredHeight);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(160, preferredHeight);
    }

    @Override
    protected final void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            hitAreas.clear();
            Insets insets = getInsets();
            Rectangle area = new Rectangle(insets.left, insets.top, getWidth() - insets.left - insets.right,
                    getHeight() - insets.top - insets.bottom);
            if (isEmpty()) {
                paintEmpty(g2, area);
            } else {
                paintChart(g2, area);
            }
        } finally {
            g2.dispose();
        }
    }

    private void paintEmpty(Graphics2D g, Rectangle area) {
        g.setFont(ThemeManager.font(12.5f));
        g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
        FontMetrics metrics = g.getFontMetrics();
        int x = area.x + (area.width - metrics.stringWidth(emptyMessage)) / 2;
        int y = area.y + area.height / 2 + metrics.getAscent() / 2 - 2;
        g.drawString(emptyMessage, Math.max(area.x, x), y);
    }

    /** Text width helper for subclasses. */
    protected static int textWidth(Graphics2D g, String text) {
        return g.getFontMetrics().stringWidth(text);
    }

    /** Shortens a name with an ellipsis so it never overflows its column. */
    protected static String fit(String text, FontMetrics metrics, int width) {
        if (metrics.stringWidth(text) <= width) {
            return text;
        }
        String ellipsis = "\u2026";
        int end = text.length();
        while (end > 1 && metrics.stringWidth(text.substring(0, end) + ellipsis) > width) {
            end--;
        }
        return text.substring(0, end) + ellipsis;
    }
}
