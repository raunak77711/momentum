package momentum.components;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JLayeredPane;
import javax.swing.JPanel;
import javax.swing.JRootPane;
import javax.swing.SwingUtilities;
import javax.swing.Timer;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Short, non-blocking confirmation at the bottom of the window ("Activity added"),
 * optionally with one action such as "Undo". It disappears after a few seconds and is
 * announced to screen readers through its accessible name.
 */
public final class Toast extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int VISIBLE_MS = 3600;
    private static Toast current;

    /** Kind of message, which picks the icon. */
    public enum Kind {
        SUCCESS, ERROR, INFO
    }

    private final Timer timer;

    private Toast(String message, Kind kind, String actionText, Runnable action) {
        super(new BorderLayout(10, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(10, 14, 10, actionText == null ? 16 : 8));
        Glyph glyph = kind == Kind.SUCCESS ? Glyph.CIRCLE_CHECK : kind == Kind.ERROR ? Glyph.ALERT : Glyph.INFO;
        Token iconColor = kind == Kind.ERROR ? Token.DANGER : kind == Kind.SUCCESS ? Token.SUCCESS : Token.ON_INK;
        JLabel text = Ui.label(message, ThemeManager.font(13f), Token.ON_INK);
        text.setIcon(new LineIcon(glyph, 17, iconColor, 2f));
        text.setIconTextGap(10);
        add(text, BorderLayout.CENTER);
        if (actionText != null) {
            JButton button = new JButton(actionText);
            button.setFont(ThemeManager.semibold(12.5f));
            button.setForeground(ThemeManager.color(Token.ON_INK));
            button.putClientProperty("JButton.buttonType", "toolBarButton");
            button.addActionListener(e -> {
                dismiss();
                action.run();
            });
            add(button, BorderLayout.EAST);
        }
        getAccessibleContext().setAccessibleName(message);
        timer = new Timer(VISIBLE_MS, e -> dismiss());
        timer.setRepeats(false);
    }

    /** Shows a message in the window that contains {@code anchor}. */
    public static void show(Component anchor, String message, Kind kind) {
        show(anchor, message, kind, null, null);
    }

    public static void show(Component anchor, String message, Kind kind, String actionText, Runnable action) {
        JRootPane root = SwingUtilities.getRootPane(anchor);
        if (root == null) {
            return;
        }
        if (current != null) {
            current.dismiss();
        }
        Toast toast = new Toast(message, kind, actionText, action);
        JLayeredPane layers = root.getLayeredPane();
        Dimension size = toast.getPreferredSize();
        int width = Math.min(size.width, layers.getWidth() - 48);
        toast.setBounds((layers.getWidth() - width) / 2, layers.getHeight() - size.height - 28, width, size.height);
        layers.add(toast, JLayeredPane.POPUP_LAYER);
        layers.revalidate();
        layers.repaint();
        current = toast;
        toast.timer.start();
    }

    private void dismiss() {
        timer.stop();
        JComponent parent = (JComponent) getParent();
        if (parent != null) {
            parent.remove(this);
            parent.repaint(getBounds());
        }
        if (current == this) {
            current = null;
        }
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(ThemeManager.color(Token.INK));
        g2.fillRoundRect(0, 0, getWidth(), getHeight(), 12, 12);
        g2.dispose();
    }
}
