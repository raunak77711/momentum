package momentum.components;

import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingConstants;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Friendly placeholder shown when a list or chart has nothing to show yet: an icon in a
 * soft circle, a short title, one helpful sentence and an optional action.
 */
public class EmptyStatePanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JLabel titleLabel;
    private final JLabel messageLabel;

    public EmptyStatePanel(Glyph glyph, String title, String message, JButton action) {
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        JComponent badge = new IconBadge(glyph);
        titleLabel = Ui.subheading(title);
        messageLabel = Ui.muted(message);
        titleLabel.setHorizontalAlignment(SwingConstants.CENTER);
        messageLabel.setHorizontalAlignment(SwingConstants.CENTER);

        add(Box.createVerticalGlue());
        addCentered(badge);
        add(Box.createVerticalStrut(12));
        addCentered(titleLabel);
        add(Box.createVerticalStrut(4));
        addCentered(messageLabel);
        if (action != null) {
            add(Box.createVerticalStrut(14));
            addCentered(action);
        }
        add(Box.createVerticalGlue());
    }

    public void setText(String title, String message) {
        titleLabel.setText(title);
        messageLabel.setText(message);
    }

    private void addCentered(JComponent component) {
        component.setAlignmentX(Component.CENTER_ALIGNMENT);
        add(component);
    }

    /** 44px circle in the surface colour with an outline icon inside. */
    private static final class IconBadge extends PaintedComponent {
        private static final long serialVersionUID = 1L;
        private final LineIcon icon;

        IconBadge(Glyph glyph) {
            super(javax.accessibility.AccessibleRole.ICON);
            icon = new LineIcon(glyph, 20, Token.TEXT_SECONDARY);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(44, 44);
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(ThemeManager.surface());
            g2.fillOval(0, 0, 44, 44);
            g2.setColor(ThemeManager.border());
            g2.drawOval(0, 0, 43, 43);
            g2.dispose();
            icon.paintIcon(this, g, 12, 12);
        }
    }
}
