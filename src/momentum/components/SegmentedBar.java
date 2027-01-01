package momentum.components;

import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * One whole split into a few parts (activity status distribution), drawn as a tall
 * segmented bar with a legend below it.
 * <p>
 * Each part is its own block with 4px corners and a 2px gap. A part's share is printed
 * inside it only when it fits; the legend always lists every part with its count, so no
 * value depends on colour alone.
 */
public class SegmentedBar extends ChartPanel {

    private static final long serialVersionUID = 1L;
    private static final int BAR_HEIGHT = 28;
    private static final int GAP = 2;

    /** One part of the whole. */
    public record Part(String name, int value, Token color, Token labelColor) {
    }

    private List<Part> parts = new ArrayList<>();

    public SegmentedBar() {
        super(96);
        setEmptyMessage("No activities to summarise yet.");
    }

    public void setParts(List<Part> parts) {
        this.parts = new ArrayList<>(parts);
        StringBuilder description = new StringBuilder();
        for (Part part : parts) {
            description.append(part.name()).append(": ").append(part.value()).append(". ");
        }
        getAccessibleContext().setAccessibleDescription(description.toString());
        repaint();
    }

    private int total() {
        int total = 0;
        for (Part part : parts) {
            total += part.value();
        }
        return total;
    }

    @Override
    protected boolean isEmpty() {
        return total() == 0;
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        int total = total();
        int visibleParts = 0;
        for (Part part : parts) {
            if (part.value() > 0) {
                visibleParts++;
            }
        }
        double available = area.width - GAP * Math.max(0, visibleParts - 1);
        double x = area.x;
        int y = area.y + 4;
        int index = 0;
        g.setFont(ThemeManager.semibold(11.5f));
        FontMetrics metrics = g.getFontMetrics();
        for (Part part : parts) {
            if (part.value() > 0) {
                double width = available * part.value() / total;
                g.setColor(ThemeManager.color(part.color()));
                g.fill(new RoundRectangle2D.Double(x, y, width, BAR_HEIGHT, 8, 8));
                String share = Math.round(part.value() * 100.0 / total) + "%";
                int textWidth = metrics.stringWidth(share);
                if (textWidth + 16 <= width) {
                    g.setColor(ThemeManager.color(part.labelColor()));
                    g.drawString(share, (float) (x + 8), y + (BAR_HEIGHT + metrics.getAscent()) / 2f - 2);
                }
                addHitArea(new Rectangle2D.Double(x, y, width, BAR_HEIGHT),
                        part.name() + " \u00B7 " + part.value() + " (" + share + ")", index);
                x += width + GAP;
            }
            index++;
        }

        // legend: swatch, name and count for every part (in block order), wrapping when the card is narrow
        int legendY = y + BAR_HEIGHT + 22;
        int legendX = area.x;
        for (Part part : parts) {
            g.setFont(ThemeManager.font(12.5f));
            int nameWidth = g.getFontMetrics().stringWidth(part.name());
            g.setFont(ThemeManager.semibold(12.5f));
            String count = String.valueOf(part.value());
            int countWidth = TabularNumbers.stringWidth(g.getFontMetrics(), count);
            int itemWidth = 16 + nameWidth + 6 + countWidth;
            if (legendX > area.x && legendX + itemWidth > area.x + area.width) {
                legendX = area.x;
                legendY += 22;
            }
            g.setColor(ThemeManager.color(part.color()));
            g.fillRoundRect(legendX, legendY - 9, 10, 10, 4, 4);
            g.setFont(ThemeManager.font(12.5f));
            g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
            g.drawString(part.name(), legendX + 16, legendY);
            g.setFont(ThemeManager.semibold(12.5f));
            g.setColor(ThemeManager.color(Token.TEXT_PRIMARY));
            TabularNumbers.draw(g, count, legendX + 16 + nameWidth + 6, legendY);
            legendX += itemWidth + 20;
        }
    }
}
