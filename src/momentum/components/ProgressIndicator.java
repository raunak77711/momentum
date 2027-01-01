package momentum.components;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * A thin meter (rounded bar) showing a percentage. The unfilled track is a lighter step
 * of the same grey, so the whole bar reads as one measure.
 */
public class ProgressIndicator extends PaintedComponent {

    private static final long serialVersionUID = 1L;

    private int percent;
    private final int thickness;
    private Token fillToken = Token.CHART_EMPHASIS;

    public ProgressIndicator(int thickness) {
        super(AccessibleRole.PROGRESS_BAR);
        this.thickness = thickness;
        setOpaque(false);
    }

    /** Sets the value (clamped to 0-100). */
    public void setPercent(int percent) {
        this.percent = Math.max(0, Math.min(100, percent));
        getAccessibleContext().setAccessibleDescription(this.percent + " percent");
        repaint();
    }

    public int getPercent() {
        return percent;
    }

    /** Colour of the filled part (e.g. SUCCESS when a goal is complete). */
    public void setFillToken(Token fillToken) {
        this.fillToken = fillToken;
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(120, thickness);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(24, thickness);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, thickness);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        int y = (getHeight() - thickness) / 2;
        int width = getWidth();
        g2.setColor(ThemeManager.color(Token.BORDER));
        g2.fillRoundRect(0, y, width, thickness, thickness, thickness);
        if (percent > 0) {
            int filled = Math.max(thickness, (int) Math.round(width * percent / 100.0));
            g2.setColor(ThemeManager.color(fillToken));
            g2.fillRoundRect(0, y, filled, thickness, thickness, thickness);
        }
        g2.dispose();
    }

}
