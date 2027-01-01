package momentum.components;

import java.awt.BasicStroke;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Arc2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.util.ArrayList;
import java.util.List;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * One whole split into a few parts, drawn as a ring (a donut chart) with a legend beside it.
 * The dashboard uses it for completed time per category and for activities per priority.
 * <p>
 * Slices start at 12 o'clock and run clockwise in the order given, with a 2px gap between
 * them. The middle of the ring shows the total; while the mouse is over a slice or its legend
 * row, the middle shows that part's share instead and the slice is drawn slightly thicker.
 * The legend lists every part with its value and share, so no value depends on colour alone.
 * Callers keep the list short (at most five parts) by folding small parts into "Other".
 */
public class DonutChart extends ChartPanel {

    private static final long serialVersionUID = 1L;
    private static final int MAX_DIAMETER = 148;
    private static final int RING_WIDTH = 20;
    private static final int HOVER_GROW = 4;     // extra ring width of the slice under the mouse
    private static final int GAP = 2;            // surface gap between two slices
    private static final int LEGEND_GAP = 28;    // space between the ring and the legend
    private static final int MAX_LEGEND_WIDTH = 300;
    private static final int ROW_HEIGHT = 26;

    /** One part of the whole: its name, value, the value as text (e.g. "1h 30m") and its colour. */
    public record Slice(String name, int value, String valueText, Token color) {
    }

    private List<Slice> slices = new ArrayList<>();
    private String totalText = "";
    private String totalLabel = "";

    public DonutChart(String emptyMessage) {
        super(MAX_DIAMETER + 2 * HOVER_GROW);
        setEmptyMessage(emptyMessage);
    }

    /**
     * Sets the parts and the text in the middle of the ring.
     *
     * @param slices     the parts in drawing order; parts with value 0 are listed but not drawn
     * @param totalText  the whole, e.g. "5h 20m"
     * @param totalLabel a word under the total, e.g. "completed"
     */
    public void setSlices(List<Slice> slices, String totalText, String totalLabel) {
        this.slices = new ArrayList<>(slices);
        this.totalText = totalText;
        this.totalLabel = totalLabel;
        int total = total();
        StringBuilder description = new StringBuilder("Total ").append(totalText).append(". ");
        for (Slice slice : slices) {
            description.append(slice.name()).append(": ").append(slice.valueText())
                    .append(" (").append(share(slice.value(), total)).append("). ");
        }
        getAccessibleContext().setAccessibleDescription(description.toString());
        repaint();
    }

    private int total() {
        int total = 0;
        for (Slice slice : slices) {
            total += slice.value();
        }
        return total;
    }

    /** "28%" share text that never divides by zero. */
    private static String share(int part, int total) {
        return total == 0 ? "0%" : Math.round(part * 100.0 / total) + "%";
    }

    @Override
    protected boolean isEmpty() {
        return total() == 0;
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        int total = total();
        int diameter = (int) Math.min(MAX_DIAMETER,
                Math.min(area.height - 2 * HOVER_GROW, (area.width - 2 * HOVER_GROW) * 0.42));
        int ringSpace = diameter + 2 * HOVER_GROW;
        int legendWidth = Math.min(MAX_LEGEND_WIDTH, area.width - ringSpace - LEGEND_GAP);
        // ring and legend are centred together inside the card
        int left = area.x + Math.max(0, (area.width - ringSpace - LEGEND_GAP - legendWidth) / 2);
        double centerX = left + ringSpace / 2.0;
        double centerY = area.y + area.height / 2.0;

        paintRing(g, total, centerX, centerY, diameter);
        paintCentre(g, total, centerX, centerY, diameter - 2 * RING_WIDTH);
        paintLegend(g, total, left + ringSpace + LEGEND_GAP, (int) centerY, legendWidth);
    }

    /** Draws each slice as a thick arc along the middle of the ring. */
    private void paintRing(Graphics2D g, int total, double centerX, double centerY, int diameter) {
        double radius = (diameter - RING_WIDTH) / 2.0;           // radius of the ring's centre line
        int drawnSlices = 0;
        for (Slice slice : slices) {
            if (slice.value() > 0) {
                drawnSlices++;
            }
        }
        // a 2px gap measured along the centre line, turned into degrees; none for a single slice
        double gapDegrees = drawnSlices > 1 ? Math.toDegrees(GAP / radius) : 0;

        double start = 90;                                      // 12 o'clock
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            if (slice.value() <= 0) {
                continue;
            }
            double sweep = 360.0 * slice.value() / total;
            boolean hovered = getHoverIndex() == i;
            double r = hovered ? radius + HOVER_GROW / 2.0 : radius;
            BasicStroke stroke = new BasicStroke(hovered ? RING_WIDTH + HOVER_GROW : RING_WIDTH,
                    BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER);
            // negative extent = clockwise; very small slices still get a visible sliver
            Arc2D arc = new Arc2D.Double(centerX - r, centerY - r, 2 * r, 2 * r, start - gapDegrees / 2,
                    -Math.max(0.8, sweep - gapDegrees), Arc2D.OPEN);
            g.setColor(ThemeManager.color(slice.color()));
            g.setStroke(stroke);
            g.draw(arc);
            addHitArea(stroke.createStrokedShape(arc), tooltip(slice, total), i);
            start -= sweep;
        }
    }

    /** The total in the middle of the ring, or the share of the part under the mouse. */
    private void paintCentre(Graphics2D g, int total, double centerX, double centerY, int innerDiameter) {
        String value = totalText;
        String label = totalLabel;
        int hover = getHoverIndex();
        if (hover >= 0 && hover < slices.size()) {
            value = share(slices.get(hover).value(), total);
            label = slices.get(hover).name();
        }
        int maxWidth = innerDiameter - 16;

        // the biggest size from 20pt down to 14pt at which the value fits inside the ring
        float size = 20f;
        g.setFont(ThemeManager.semibold(size));
        while (size > 14f && g.getFontMetrics().stringWidth(value) > maxWidth) {
            size -= 1f;
            g.setFont(ThemeManager.semibold(size));
        }
        FontMetrics valueMetrics = g.getFontMetrics();
        g.setFont(ThemeManager.font(11.5f));
        FontMetrics labelMetrics = g.getFontMetrics();
        label = fit(label, labelMetrics, maxWidth);

        int blockHeight = valueMetrics.getAscent() + 4 + labelMetrics.getAscent();
        float valueBaseline = (float) (centerY - blockHeight / 2.0 + valueMetrics.getAscent()) - 1;
        float labelBaseline = valueBaseline + 4 + labelMetrics.getAscent();

        // a single figure, not a column, so its digits keep their natural spacing
        g.setFont(ThemeManager.semibold(size));
        g.setColor(ThemeManager.color(Token.TEXT_PRIMARY));
        g.drawString(value, (float) (centerX - valueMetrics.stringWidth(value) / 2.0), valueBaseline);
        g.setFont(ThemeManager.font(11.5f));
        g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
        g.drawString(label, (float) (centerX - labelMetrics.stringWidth(label) / 2.0), labelBaseline);
    }

    /** One row per part: colour swatch, name, value and share, centred next to the ring. */
    private void paintLegend(Graphics2D g, int total, int x, int centerY, int width) {
        g.setFont(ThemeManager.font(12.5f));
        FontMetrics nameMetrics = g.getFontMetrics();
        int shareWidth = TabularNumbers.stringWidth(nameMetrics, "100%");
        g.setFont(ThemeManager.semibold(12.5f));
        FontMetrics valueMetrics = g.getFontMetrics();
        int valueWidth = 0;
        for (Slice slice : slices) {
            valueWidth = Math.max(valueWidth, TabularNumbers.stringWidth(valueMetrics, slice.valueText()));
        }
        int right = x + width;
        int valueRight = right - shareWidth - 14;
        int nameLeft = x + 18;
        int nameWidth = Math.max(20, valueRight - valueWidth - 14 - nameLeft);

        int top = centerY - slices.size() * ROW_HEIGHT / 2;
        for (int i = 0; i < slices.size(); i++) {
            Slice slice = slices.get(i);
            int rowTop = top + i * ROW_HEIGHT;
            float baseline = rowTop + (ROW_HEIGHT + nameMetrics.getAscent()) / 2f - 2;
            if (getHoverIndex() == i) {
                g.setColor(ThemeManager.color(Token.SURFACE));
                g.fill(new RoundRectangle2D.Double(x - 8, rowTop, width + 16, ROW_HEIGHT, 8, 8));
            }
            g.setColor(ThemeManager.color(slice.color()));
            g.fill(new RoundRectangle2D.Double(x, rowTop + ROW_HEIGHT / 2.0 - 5, 10, 10, 4, 4));

            g.setFont(ThemeManager.font(12.5f));
            g.setColor(ThemeManager.color(Token.TEXT_PRIMARY));
            g.drawString(fit(slice.name(), nameMetrics, nameWidth), nameLeft, baseline);

            g.setFont(ThemeManager.semibold(12.5f));
            TabularNumbers.draw(g, slice.valueText(),
                    valueRight - TabularNumbers.stringWidth(valueMetrics, slice.valueText()), baseline);

            String share = share(slice.value(), total);
            g.setFont(ThemeManager.font(12.5f));
            g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
            TabularNumbers.draw(g, share, right - TabularNumbers.stringWidth(nameMetrics, share), baseline);

            addHitArea(new Rectangle2D.Double(x - 8, rowTop, width + 16, ROW_HEIGHT), tooltip(slice, total), i);
        }
    }

    private static String tooltip(Slice slice, int total) {
        return slice.name() + " \u00B7 " + slice.valueText() + " (" + share(slice.value(), total) + ")";
    }
}
