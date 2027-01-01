package momentum.components;

import java.awt.BorderLayout;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.LayoutManager;
import java.awt.RenderingHints;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JPanel;

import momentum.util.ThemeManager;

/**
 * A rounded panel with a hairline border: the basic container of every screen.
 * It has no shadow on purpose (flat, calm surfaces).
 */
public class Card extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int ARC = 14;

    public Card() {
        this(new BorderLayout(), 20);
    }

    public Card(LayoutManager layout, int padding) {
        super(layout);
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(padding, padding, padding, padding));
    }

    /** Card with a heading row (title on the left, optional actions on the right) above the content. */
    public static Card titled(String title, JComponent actions, JComponent content) {
        Card card = new Card(new BorderLayout(0, Ui.GAP_L), 20);
        JPanel header = Ui.transparent(new BorderLayout(Ui.GAP_M, 0));
        header.add(Ui.heading(title), BorderLayout.WEST);
        if (actions != null) {
            header.add(actions, BorderLayout.EAST);
        }
        card.add(header, BorderLayout.NORTH);
        card.add(content, BorderLayout.CENTER);
        return card;
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setColor(ThemeManager.card());
        g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        g2.setColor(ThemeManager.border());
        g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, ARC, ARC);
        g2.dispose();
        super.paintComponent(g);
    }
}
