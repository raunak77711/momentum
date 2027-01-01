package momentum.components;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.JButton;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * One sidebar entry: outline icon + label. The selected page gets a soft surface
 * background and dark text; hover and keyboard focus are both clearly visible.
 */
public class NavigationButton extends JButton {

    private static final long serialVersionUID = 1L;

    private boolean selected;
    private final LineIcon icon;

    public NavigationButton(String text, Glyph glyph, String shortcutHint) {
        super(text);
        this.icon = new LineIcon(glyph, 18);
        setContentAreaFilled(false);
        setBorderPainted(false);
        setFocusPainted(false);
        setRolloverEnabled(true);
        setHorizontalAlignment(LEFT);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setToolTipText(text + (shortcutHint == null ? "" : "  (" + shortcutHint + ")"));
        getAccessibleContext().setAccessibleName(text);
        setFont(ThemeManager.font(13.5f));
    }

    public void setSelectedPage(boolean selected) {
        this.selected = selected;
        setFont(selected ? ThemeManager.semibold(13.5f) : ThemeManager.font(13.5f));
        getAccessibleContext().setAccessibleDescription(selected ? "Current page" : null);
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(200, 38);
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, 38);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        boolean hover = getModel().isRollover();
        if (selected) {
            g2.setColor(ThemeManager.color(Token.SIDEBAR_SELECTED));
            g2.fillRoundRect(0, 0, w, h, 10, 10);
            g2.setColor(ThemeManager.color(Token.SIDEBAR_SELECTED_BORDER));
            g2.drawRoundRect(0, 0, w - 1, h - 1, 10, 10);
        } else if (hover) {
            g2.setColor(ThemeManager.color(Token.SIDEBAR_HOVER));
            g2.fillRoundRect(0, 0, w, h, 10, 10);
        }
        if (isFocusOwner()) {
            g2.setColor(ThemeManager.color(Token.SIDEBAR_FOCUS));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, 10, 10);
        }
        Token textToken = selected || hover ? Token.SIDEBAR_TEXT : Token.SIDEBAR_MUTED;
        setForeground(ThemeManager.color(textToken));
        icon.paintIcon(this, g2, 12, (h - 18) / 2);
        g2.setFont(getFont());
        g2.setColor(getForeground());
        int baseline = (h + g2.getFontMetrics().getAscent()) / 2 - 2;
        g2.drawString(getText(), 12 + 18 + 12, baseline);
        g2.dispose();
    }
}
