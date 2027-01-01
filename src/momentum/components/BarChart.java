package momentum.components;

import java.awt.BasicStroke;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import momentum.model.ChartPoint;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Column chart of completed minutes per period (days, weeks or months).
 * <p>
 * One series, so there is no legend: the card title says what is plotted. Columns are at
 * most 24px wide with a 4px rounded top and a square base. The current period is drawn in
 * the emphasis colour and labelled with its value; earlier periods are grey (emphasis form).
 * Gridlines are solid hairlines. Every column has a tooltip with its exact value.
 */
public class BarChart extends ChartPanel {

    private static final long serialVersionUID = 1L;
    private static final int MAX_BAR_WIDTH = 24;
    private static final int AXIS_LABEL_GAP = 8;

    private List<ChartPoint> points = new ArrayList<>();

    public BarChart() {
        super(220);
        setEmptyMessage("No completed time in this period yet.");
    }

    public void setPoints(List<ChartPoint> points) {
        this.points = new ArrayList<>(points);
        StringBuilder description = new StringBuilder("Completed time: ");
        for (ChartPoint point : points) {
            description.append(point.detail()).append(' ').append(DateUtil.formatMinutes(point.minutes())).append("; ");
        }
        getAccessibleContext().setAccessibleDescription(description.toString());
        repaint();
    }

    @Override
    protected boolean isEmpty() {
        for (ChartPoint point : points) {
            if (point.minutes() > 0) {
                return false;
            }
        }
        return true;
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        int max = 0;
        for (ChartPoint point : points) {
            max = Math.max(max, point.minutes());
        }
        int[] ticks = niceTicks(max);
        int top = ticks[ticks.length - 1];

        g.setFont(ThemeManager.font(11f));
        FontMetrics metrics = g.getFontMetrics();
        int axisWidth = 0;
        for (int tick : ticks) {
            axisWidth = Math.max(axisWidth, TabularNumbers.stringWidth(metrics, tickLabel(tick, top)));
        }
        int labelBand = metrics.getHeight() + AXIS_LABEL_GAP;
        int plotLeft = area.x + axisWidth + 10;
        int plotTop = area.y + metrics.getHeight() + 4;          // room for the value label
        int plotBottom = area.y + area.height - labelBand;
        int plotWidth = area.x + area.width - plotLeft;
        int plotHeight = plotBottom - plotTop;

        // gridlines and y-axis ticks (tabular digits so they line up)
        g.setStroke(new BasicStroke(1f));
        for (int tick : ticks) {
            int y = plotBottom - (int) Math.round(plotHeight * tick / (double) top);
            g.setColor(ThemeManager.color(tick == 0 ? Token.BORDER_STRONG : Token.GRIDLINE));
            g.drawLine(plotLeft, y, plotLeft + plotWidth, y);
            g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
            String label = tickLabel(tick, top);
            TabularNumbers.draw(g, label, plotLeft - 10 - TabularNumbers.stringWidth(metrics, label),
                    y + metrics.getAscent() / 2f - 2);
        }

        int count = points.size();
        double slot = plotWidth / (double) count;
        double barWidth = Math.min(MAX_BAR_WIDTH, slot * 0.5);
        for (int i = 0; i < count; i++) {
            ChartPoint point = points.get(i);
            double centerX = plotLeft + slot * i + slot / 2;
            double height = plotHeight * point.minutes() / (double) top;
            double x = centerX - barWidth / 2;
            double y = plotBottom - height;
            boolean hovered = getHoverIndex() == i;

            if (point.minutes() > 0) {
                Token fill = point.current() || hovered ? Token.CHART_EMPHASIS : Token.CHART_MUTED;
                g.setColor(ThemeManager.color(fill));
                g.fill(topRoundedBar(x, y, barWidth, height, Math.min(4, height)));
            }
            // the hit area covers the whole column slot, so short bars are easy to hover
            addHitArea(new Rectangle2D.Double(plotLeft + slot * i, plotTop, slot, plotHeight + labelBand),
                    point.detail() + " \u00B7 " + DateUtil.formatMinutes(point.minutes()) + " completed", i);

            // category label under each column
            g.setFont(ThemeManager.font(11f));
            g.setColor(ThemeManager.color(point.current() ? Token.TEXT_PRIMARY : Token.TEXT_SECONDARY));
            int labelWidth = g.getFontMetrics().stringWidth(point.label());
            g.drawString(point.label(), (float) (centerX - labelWidth / 2.0),
                    plotBottom + AXIS_LABEL_GAP + g.getFontMetrics().getAscent());

            // direct label only on the current (or hovered) column, never on every bar
            if ((point.current() || hovered) && point.minutes() > 0) {
                g.setFont(ThemeManager.semibold(11.5f));
                g.setColor(ThemeManager.color(Token.TEXT_PRIMARY));
                String value = DateUtil.formatMinutes(point.minutes());
                int valueWidth = g.getFontMetrics().stringWidth(value);
                g.drawString(value, (float) (centerX - valueWidth / 2.0), (float) (y - 6));
            }
        }
    }

    /** Column with rounded top corners and a square base, growing from the baseline. */
    private static Path2D topRoundedBar(double x, double y, double w, double h, double r) {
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

    /** Four or five clean tick values from 0 up to just above the maximum. */
    static int[] niceTicks(int maxMinutes) {
        int[] steps = {15, 30, 60, 120, 180, 240, 300, 600, 1200, 1800, 3000, 6000, 12000};
        int step = steps[steps.length - 1];
        for (int candidate : steps) {
            if (maxMinutes <= candidate * 4) {
                step = candidate;
                break;
            }
        }
        int tickCount = Math.max(1, (int) Math.ceil(maxMinutes / (double) step));
        int[] ticks = new int[tickCount + 1];
        for (int i = 0; i <= tickCount; i++) {
            ticks[i] = i * step;
        }
        return ticks;
    }

    /** Minutes under two hours, otherwise whole hours (one style per axis). */
    private static String tickLabel(int minutes, int top) {
        if (top < 120) {
            return minutes + "m";
        }
        return (minutes % 60 == 0 ? String.valueOf(minutes / 60) : String.format("%.1f", minutes / 60.0)) + "h";
    }
}
