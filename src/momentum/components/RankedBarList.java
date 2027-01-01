package momentum.components;

import java.awt.Dimension;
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
 * Horizontal bars ranked largest first, one hue (category distribution). Bars on one
 * baseline compare more exactly than slices of a pie. Each row shows the name, the bar
 * and its value at the tip; long lists are cut after {@link #MAX_ROWS} with a note.
 */
public class RankedBarList extends ChartPanel {

    private static final long serialVersionUID = 1L;
    private static final int ROW_HEIGHT = 30;
    private static final int MAX_ROWS = 7;

    /** One row: a name, its value and the tooltip text. */
    public record Row(String name, int value, String tooltip) {
    }

    private List<Row> rows = new ArrayList<>();

    public RankedBarList() {
        super(ROW_HEIGHT * 4);
        setEmptyMessage("No activities in any category yet.");
    }

    /** Rows must already be ordered largest first. Rows with value 0 are not drawn. */
    public void setRows(List<Row> rows) {
        this.rows = new ArrayList<>();
        for (Row row : rows) {
            if (row.value() > 0) {
                this.rows.add(row);
            }
        }
        StringBuilder description = new StringBuilder();
        for (Row row : this.rows) {
            description.append(row.name()).append(' ').append(row.value()).append("; ");
        }
        getAccessibleContext().setAccessibleDescription(description.toString());
        revalidate();
        repaint();
    }

    @Override
    public Dimension getPreferredSize() {
        int shown = Math.max(3, Math.min(rows.size(), MAX_ROWS)) + (rows.size() > MAX_ROWS ? 1 : 0);
        return new Dimension(300, shown * ROW_HEIGHT);
    }

    @Override
    protected boolean isEmpty() {
        return rows.isEmpty();
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        int max = rows.get(0).value();
        for (Row row : rows) {
            max = Math.max(max, row.value());
        }
        g.setFont(ThemeManager.font(12.5f));
        FontMetrics metrics = g.getFontMetrics();
        // the name column fits the longest name, but never takes more than 45% of the width
        int widestName = 0;
        for (Row row : rows) {
            widestName = Math.max(widestName, metrics.stringWidth(row.name()));
        }
        int nameWidth = Math.min(widestName, Math.max(90, (int) (area.width * 0.45)));
        g.setFont(ThemeManager.semibold(12.5f));
        int valueWidth = TabularNumbers.stringWidth(g.getFontMetrics(), String.valueOf(max)) + 10;
        int barLeft = area.x + nameWidth + 12;
        int barMaxWidth = Math.max(20, area.x + area.width - barLeft - valueWidth);

        int shown = Math.min(rows.size(), MAX_ROWS);
        for (int i = 0; i < shown; i++) {
            Row row = rows.get(i);
            int rowTop = area.y + i * ROW_HEIGHT;
            int centerY = rowTop + ROW_HEIGHT / 2;

            g.setFont(ThemeManager.font(12.5f));
            g.setColor(ThemeManager.color(Token.TEXT_PRIMARY));
            g.drawString(fit(row.name(), metrics, nameWidth), area.x, centerY + metrics.getAscent() / 2 - 2);

            double barWidth = Math.max(4, barMaxWidth * row.value() / (double) max);
            // one hue for every bar: the ranking, not the colour, carries the meaning
            g.setColor(ThemeManager.color(getHoverIndex() == i ? Token.INK_HOVER : Token.CHART_EMPHASIS));
            g.fill(new RoundRectangle2D.Double(barLeft, centerY - 4, barWidth, 8, 8, 8));

            g.setFont(ThemeManager.semibold(12.5f));
            g.setColor(ThemeManager.color(Token.TEXT_PRIMARY));
            TabularNumbers.draw(g, String.valueOf(row.value()), (float) (barLeft + barWidth + 8),
                    centerY + g.getFontMetrics().getAscent() / 2f - 2);
            addHitArea(new Rectangle2D.Double(area.x, rowTop, area.width, ROW_HEIGHT), row.tooltip(), i);
        }
        if (rows.size() > MAX_ROWS) {
            g.setFont(ThemeManager.font(12f));
            g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
            g.drawString("+ " + (rows.size() - MAX_ROWS) + " more categories (see Categories)", area.x,
                    area.y + shown * ROW_HEIGHT + ROW_HEIGHT / 2 + 4);
        }
    }
}
