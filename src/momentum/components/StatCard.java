package momentum.components;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * KPI tile: a sentence-case label, one large figure and an optional caption or meter.
 * The figure keeps the font's natural (proportional) digits, which read best at large size.
 */
public class StatCard extends Card {

    private static final long serialVersionUID = 1L;

    private final JLabel valueLabel;
    private final JLabel captionLabel;
    private ProgressIndicator meter;

    /**
     * @param label     what the figure means, e.g. "Completed"
     * @param dotToken  optional status colour shown as a small dot before the label (null for none)
     */
    public StatCard(String label, Token dotToken) {
        super(new BorderLayout(), 18);
        JPanel content = new JPanel();
        content.setOpaque(false);
        content.setLayout(new BoxLayout(content, BoxLayout.Y_AXIS));

        JLabel title = Ui.muted(label);
        if (dotToken != null) {
            title.setIcon(new Dot(dotToken));
            title.setIconTextGap(7);
        }
        valueLabel = Ui.label("0", ThemeManager.semibold(26f), Token.TEXT_PRIMARY);
        captionLabel = Ui.caption(" ");

        title.setAlignmentX(LEFT_ALIGNMENT);
        valueLabel.setAlignmentX(LEFT_ALIGNMENT);
        captionLabel.setAlignmentX(LEFT_ALIGNMENT);
        content.add(title);
        content.add(Box.createVerticalStrut(6));
        content.add(valueLabel);
        content.add(Box.createVerticalStrut(4));
        content.add(captionLabel);
        add(content, BorderLayout.CENTER);
        getAccessibleContext().setAccessibleName(label);
    }

    /** Adds a meter under the figure (used for percentages). */
    public StatCard withMeter() {
        meter = new ProgressIndicator(6);
        meter.setAlignmentX(LEFT_ALIGNMENT);
        JComponent content = (JComponent) getComponent(0);
        content.remove(captionLabel);
        content.add(Box.createVerticalStrut(4));
        content.add(meter);
        content.add(Box.createVerticalStrut(6));
        content.add(captionLabel);
        return this;
    }

    public void setValue(String value) {
        valueLabel.setText(value);
        getAccessibleContext().setAccessibleDescription(value); // read out by screen readers with the label
    }

    public String getValue() {
        return valueLabel.getText();
    }

    public void setCaption(String caption) {
        captionLabel.setText(caption == null || caption.isEmpty() ? " " : caption);
    }

    public void setPercent(int percent) {
        if (meter != null) {
            meter.setPercent(percent);
        }
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(150, super.getMinimumSize().height);
    }

    /** Small filled circle in a status colour. */
    static final class Dot implements javax.swing.Icon {
        private final Token token;

        Dot(Token token) {
            this.token = token;
        }

        @Override
        public void paintIcon(java.awt.Component c, Graphics g, int x, int y) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(ThemeManager.color(token));
            g2.fillOval(x, y + 1, 7, 7);
            g2.dispose();
        }

        @Override
        public int getIconWidth() {
            return 7;
        }

        @Override
        public int getIconHeight() {
            return 9;
        }
    }
}
