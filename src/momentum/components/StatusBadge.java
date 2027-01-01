package momentum.components;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

import momentum.model.ActivityStatus;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Priority;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Pill with a coloured dot and a text label, e.g. "Completed" or "High". The label is
 * always shown, so meaning never depends on colour alone.
 */
public class StatusBadge extends PaintedComponent {

    private static final long serialVersionUID = 1L;

    private String text = "";
    private Token dot = Token.NEUTRAL_STATUS;
    private Token background = Token.SURFACE;
    private Token foreground = Token.TEXT_PRIMARY;

    public StatusBadge() {
        super(AccessibleRole.LABEL);
        setOpaque(false);
        setFont(ThemeManager.semibold(11.5f));
    }

    public void setStatus(ActivityStatus status) {
        switch (status) {
            case COMPLETED:
                set(status.getLabel(), Token.SUCCESS, Token.SUCCESS_SOFT, Token.SUCCESS_TEXT);
                break;
            case IN_PROGRESS:
                set(status.getLabel(), Token.WARNING, Token.WARNING_SOFT, Token.WARNING_TEXT);
                break;
            case PLANNED:
            default:
                set(status.getLabel(), Token.NEUTRAL_STATUS, Token.SURFACE, Token.TEXT_SECONDARY);
        }
    }

    /** Priority uses ink weight instead of colour: High = darkest dot, Low = lightest. */
    public void setPriority(Priority priority) {
        switch (priority) {
            case HIGH:
                set(priority.getLabel(), Token.INK, Token.SURFACE, Token.TEXT_PRIMARY);
                break;
            case MEDIUM:
                set(priority.getLabel(), Token.TEXT_SECONDARY, Token.SURFACE, Token.TEXT_PRIMARY);
                break;
            case LOW:
            default:
                set(priority.getLabel(), Token.BORDER_STRONG, Token.SURFACE, Token.TEXT_SECONDARY);
        }
    }

    /** State of an account in the Admin Console. */
    public void setAccountActive(boolean active) {
        if (active) {
            set("Active", Token.SUCCESS, Token.SUCCESS_SOFT, Token.SUCCESS_TEXT);
        } else {
            set("Deactivated", Token.NEUTRAL_STATUS, Token.SURFACE, Token.TEXT_SECONDARY);
        }
    }

    /** How an operation in the audit log ended. */
    public void setOutcome(Outcome outcome) {
        switch (outcome) {
            case SUCCESS:
                set(outcome.toString(), Token.SUCCESS, Token.SUCCESS_SOFT, Token.SUCCESS_TEXT);
                break;
            case DENIED:
                set(outcome.toString(), Token.WARNING, Token.WARNING_SOFT, Token.WARNING_TEXT);
                break;
            case FAILED:
            default:
                set(outcome.toString(), Token.DANGER, Token.DANGER_SOFT, Token.DANGER_TEXT);
        }
    }

    private void set(String text, Token dot, Token background, Token foreground) {
        this.text = text;
        this.dot = dot;
        this.background = background;
        this.foreground = foreground;
        getAccessibleContext().setAccessibleName(text);
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        return new Dimension(metrics.stringWidth(text) + 30, 22);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        Dimension size = getPreferredSize();
        int y = (getHeight() - size.height) / 2;
        g2.setColor(ThemeManager.color(background));
        g2.fillRoundRect(0, y, size.width, size.height, size.height, size.height);
        g2.setColor(ThemeManager.color(dot));
        g2.fillOval(10, y + size.height / 2 - 3, 6, 6);
        g2.setFont(getFont());
        g2.setColor(ThemeManager.color(foreground));
        FontMetrics metrics = g2.getFontMetrics();
        g2.drawString(text, 21, y + (size.height + metrics.getAscent()) / 2 - 2);
        g2.dispose();
    }
}
