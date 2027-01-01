package momentum.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.geom.Path2D;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.BrandLogo;
import momentum.components.Ui;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Dark brand panel on the left of the sign-in screen: the Momentum logo, the tagline
 * and a quiet illustration of a week of growing bars, the idea behind the product.
 */
public class BrandPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    /** The panel of the user sign-in. */
    static BrandPanel forUsers() {
        return new BrandPanel("Small actions. Meaningful progress.", "Plan your activities, follow your goals and "
                + "see your progress, all stored on this computer.");
    }

    /** The same panel with the wording of the Admin Console (its colours come from the admin theme). */
    static BrandPanel forAdministrators() {
        return new BrandPanel("Admin Console", "Look after the accounts and activity records that are stored on "
                + "this computer.");
    }

    private BrandPanel(String tagline, String description) {
        super(new BorderLayout());
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(44, 48, 48, 48));

        JPanel logoRow = Ui.transparent(new BorderLayout());
        logoRow.add(new BrandLogo("logo-full", 30, Token.BRAND_TEXT), BorderLayout.WEST);
        add(logoRow, BorderLayout.NORTH);

        JLabel headline = Ui.label("Build better days.", ThemeManager.semibold(30f), Token.BRAND_TEXT);
        JLabel line = Ui.label(tagline, ThemeManager.font(15f), Token.BRAND_MUTED);
        JLabel detail = Ui.label("<html>" + description + "</html>", ThemeManager.font(13f), Token.BRAND_MUTED);
        detail.setPreferredSize(new Dimension(340, detail.getPreferredSize().height * 2 + 4));
        JComponent text = Ui.column(10, new WeekBars(), headline, line, detail);
        add(text, BorderLayout.SOUTH);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(460, 600);
    }

    @Override
    protected void paintComponent(Graphics g) {
        g.setColor(ThemeManager.color(Token.BRAND_PANEL));
        g.fillRect(0, 0, getWidth(), getHeight());
        super.paintComponent(g);
    }

    /** Seven thin bars, one per day, growing towards today (the brightest bar). */
    private static final class WeekBars extends momentum.components.PaintedComponent {
        private static final long serialVersionUID = 1L;
        private static final double[] HEIGHTS = {0.28, 0.36, 0.33, 0.5, 0.58, 0.74, 1.0};

        WeekBars() {
            super(javax.accessibility.AccessibleRole.ICON);
            getAccessibleContext().setAccessibleName("Illustration: a week of growing progress bars");
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(7 * 14 + 6 * 10, 110);
        }

        @Override
        public Dimension getMaximumSize() {
            return getPreferredSize();
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            int barWidth = 14;
            int gap = 10;
            int baseline = getHeight() - 22;
            for (int i = 0; i < HEIGHTS.length; i++) {
                int height = (int) Math.round((baseline - 4) * HEIGHTS[i]);
                int x = i * (barWidth + gap);
                g2.setColor(ThemeManager.color(i == HEIGHTS.length - 1 ? Token.BRAND_TEXT : Token.BRAND_LINE));
                g2.fill(roundedTop(x, baseline - height, barWidth, height, 4));
            }
            g2.dispose();
        }

        /** Bar with rounded top corners and a square base. */
        private static Path2D roundedTop(double x, double y, double w, double h, double r) {
            Path2D path = new Path2D.Double();
            path.moveTo(x, y + h);
            path.lineTo(x, y + r);
            path.quadTo(x, y, x + r, y);
            path.lineTo(x + w - r, y);
            path.quadTo(x + w, y, x + w, y + r);
            path.lineTo(x + w, y + h);
            path.closePath();
            return path;
        }
    }
}
