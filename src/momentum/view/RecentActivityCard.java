package momentum.view;

import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.Cursor;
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
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.StatusBadge;
import momentum.components.Ui;
import momentum.model.ActivityStatus;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * One activity in the Home screen's "Recently added" carousel: status, title and two short
 * caption lines. The card is clickable and keyboard-focusable (Enter or Space opens it).
 */
public class RecentActivityCard extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int ARC = 12;

    private boolean hover;

    public RecentActivityCard(String title, ActivityStatus status, String firstLine, String secondLine,
                              Runnable onOpen) {
        super(new BorderLayout(0, Ui.GAP_M));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(14, 16, 14, 16));
        setFocusable(true);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        getAccessibleContext().setAccessibleName(title + ", " + status.getLabel() + ", " + firstLine + ", "
                + secondLine);

        StatusBadge badge = new StatusBadge();
        badge.setStatus(status);
        JPanel top = Ui.transparent(new BorderLayout());
        top.add(badge, BorderLayout.WEST);

        JLabel titleLabel = Ui.label(title, ThemeManager.semibold(14f), Token.TEXT_PRIMARY);
        titleLabel.setToolTipText(title); // the title is cut with "..." when the card is narrow
        add(top, BorderLayout.NORTH);
        add(Ui.column(3, titleLabel, Ui.caption(firstLine), Ui.caption(secondLine)), BorderLayout.CENTER);

        addMouseListener(new MouseAdapter() {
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
        });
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

    private void setHover(boolean hover) {
        this.hover = hover;
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(hover ? ThemeManager.surface() : ThemeManager.card());
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        boolean focused = isFocusOwner();
        g2.setColor(focused ? ThemeManager.textPrimary() : hover ? ThemeManager.textSecondary() : ThemeManager.border());
        g2.setStroke(new BasicStroke(focused ? 1.5f : 1f));
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        g2.dispose();
        super.paintComponent(g);
    }
}
