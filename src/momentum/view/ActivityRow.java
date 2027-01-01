package momentum.view;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.Ui;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * One line in an activity list on the Home screen: optional tick button, title with a
 * caption underneath and a component on the right (status badge or duration). The whole
 * row is clickable and keyboard-focusable (Enter or Space opens it).
 */
public class ActivityRow extends JPanel {

    private static final long serialVersionUID = 1L;

    private boolean hover;

    public ActivityRow(String title, String caption, boolean sample, JComponent trailing, JButton tick,
                       Runnable onOpen) {
        super(new BorderLayout(Ui.GAP_M, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(9, 10, 9, 12));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(title + ", " + caption);

        if (tick != null) {
            add(tick, BorderLayout.WEST);
        }
        JLabel titleLabel = Ui.label(title, ThemeManager.semibold(13f), Token.TEXT_PRIMARY);
        JLabel captionLabel = Ui.caption(caption + (sample ? " \u00B7 Sample" : ""));
        add(Ui.column(2, titleLabel, captionLabel), BorderLayout.CENTER);
        if (trailing != null) {
            JPanel holder = Ui.transparent(new java.awt.GridBagLayout());
            holder.add(trailing);
            add(holder, BorderLayout.EAST);
        }

        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                onOpen.run();
            }

            @Override
            public void mouseEntered(MouseEvent e) {
                setHover(true);
            }

            @Override
            public void mouseExited(MouseEvent e) {
                if (!contains(e.getPoint())) {
                    setHover(false);
                }
            }
        };
        addMouseListener(mouse);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_ENTER || e.getKeyCode() == KeyEvent.VK_SPACE) {
                    onOpen.run();
                }
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
    }

    /** Round tick button: an empty circle, or a check mark when the activity is completed. */
    public static JButton tickButton(boolean completed, String accessibleName, Runnable onToggle) {
        JButton tick = new JButton(new LineIcon(completed ? Glyph.CIRCLE_CHECK : Glyph.CIRCLE, 20,
                completed ? Token.SUCCESS : Token.TEXT_TERTIARY, 1.6f));
        tick.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        tick.setToolTipText(completed ? "Mark as not done" : "Mark as completed");
        tick.getAccessibleContext().setAccessibleName(accessibleName);
        tick.setPreferredSize(new Dimension(30, 30));
        tick.addActionListener(e -> onToggle.run());
        return tick;
    }

    private void setHover(boolean hover) {
        this.hover = hover;
        repaint();
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        if (hover) {
            g2.setColor(ThemeManager.color(Token.SURFACE));
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 10, 10);
        }
        if (isFocusOwner()) {
            g2.setColor(ThemeManager.color(Token.FOCUS_RING));
            g2.setStroke(new BasicStroke(2f));
            g2.drawRoundRect(1, 1, getWidth() - 3, getHeight() - 3, 10, 10);
        }
        g2.dispose();
    }
}
