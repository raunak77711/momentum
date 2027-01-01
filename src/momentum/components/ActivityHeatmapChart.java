package momentum.components;

import java.awt.BasicStroke;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Insets;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import momentum.model.ActivityHeatmap;
import momentum.model.HeatmapDay;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Activity heatmap in the style of a GitHub contribution graph: one small square per day,
 * one column per Monday-to-Sunday week, the oldest week on the left and today in the last
 * column. A square's shade shows how many activities were completed that day, from the
 * empty grey (none) through four greens (green means "completed" in Momentum).
 * <p>
 * The squares grow or shrink with the card so that all 53 weeks fit; at the smallest size,
 * if the card is still too narrow, the oldest weeks are left out. Every square has a tooltip
 * with its date and exact figures, today's square is outlined, and a legend explains the
 * shades. Clicking a day that has completed activities notifies the day listener.
 */
public class ActivityHeatmapChart extends ChartPanel {

    private static final long serialVersionUID = 1L;
    private static final int MIN_STEP = 9;          // smallest square + gap, in pixels
    private static final int MAX_STEP = 20;         // largest square + gap
    private static final int MONTH_BAND = 20;       // month labels above the grid
    private static final int LEGEND_BAND = 34;      // legend below the grid
    private static final int DAY_LABEL_GAP = 8;
    private static final String[] DAY_LABELS = {"Mon", "", "Wed", "", "Fri", "", ""};
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH);

    private transient ActivityHeatmap heatmap;
    private transient Consumer<LocalDate> dayListener;

    public ActivityHeatmapChart() {
        super(MONTH_BAND + 7 * 12 + LEGEND_BAND);
        MouseAdapter clicks = new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                HeatmapDay day = clickableDayAt(e.getPoint());
                if (day != null) {
                    dayListener.accept(day.date());
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                setCursor(Cursor.getPredefinedCursor(clickableDayAt(e.getPoint()) != null
                        ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        };
        addMouseListener(clicks);
        addMouseMotionListener(clicks);
    }

    public void setHeatmap(ActivityHeatmap heatmap) {
        this.heatmap = heatmap;
        getAccessibleContext().setAccessibleName("Activity heatmap");
        getAccessibleContext().setAccessibleDescription("Completed activities per day from "
                + heatmap.firstDay().format(DateUtil.SHORT) + " to " + heatmap.today().format(DateUtil.SHORT) + ": "
                + activities(heatmap.totalCompleted()) + " on " + heatmap.activeDays()
                + (heatmap.activeDays() == 1 ? " day" : " days") + "; current streak " + heatmap.currentStreak()
                + ", longest streak " + heatmap.longestStreak() + ".");
        revalidate();
        repaint();
    }

    /** Called with the date when the user clicks a day that has completed activities. */
    public void setDayListener(Consumer<LocalDate> dayListener) {
        this.dayListener = dayListener;
    }

    // ================================================================ size

    /** Square + gap size that fits every week into the width, kept between MIN_STEP and MAX_STEP. */
    private int step(int width) {
        int weeks = heatmap == null ? ActivityHeatmap.WEEKS : heatmap.weekCount();
        int fit = (width - dayLabelWidth(getFontMetrics(ThemeManager.font(11f)))) / weeks;
        return Math.max(MIN_STEP, Math.min(MAX_STEP, fit));
    }

    private static int dayLabelWidth(FontMetrics metrics) {
        int widest = 0;
        for (String label : DAY_LABELS) {
            widest = Math.max(widest, metrics.stringWidth(label));
        }
        return widest + DAY_LABEL_GAP;
    }

    /** The squares are square, so the height follows the width the card gives this chart. */
    @Override
    public Dimension getPreferredSize() {
        Insets insets = getInsets();
        int width = getWidth() > 0 ? getWidth() - insets.left - insets.right : 700;
        return new Dimension(320, MONTH_BAND + 7 * step(width) + LEGEND_BAND + insets.top + insets.bottom);
    }

    @Override
    public Dimension getMinimumSize() {
        return new Dimension(160, getPreferredSize().height);
    }

    // ================================================================ painting

    @Override
    protected boolean isEmpty() {
        return heatmap == null || heatmap.days().isEmpty();
    }

    @Override
    protected void paintChart(Graphics2D g, Rectangle area) {
        List<HeatmapDay> days = heatmap.days();
        g.setFont(ThemeManager.font(11f));
        FontMetrics metrics = g.getFontMetrics();
        int labelWidth = dayLabelWidth(metrics);
        int step = step(area.width);
        int gap = Math.max(2, step / 5);
        int cell = step - gap;
        int weeks = heatmap.weekCount();
        // when even the smallest squares do not fit, the oldest weeks are left out
        int shownWeeks = Math.max(1, Math.min(weeks, (area.width - labelWidth + gap) / step));
        int firstWeek = weeks - shownWeeks;
        int gridLeft = area.x + labelWidth;
        int gridTop = area.y + MONTH_BAND;
        int gridRight = gridLeft + shownWeeks * step - gap;

        // weekday names on alternate rows (Mon, Wed, Fri) so they never crowd each other
        g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
        for (int row = 0; row < 7; row++) {
            g.drawString(DAY_LABELS[row], area.x, gridTop + row * step + (cell + metrics.getAscent()) / 2 - 1);
        }

        // month names above the first week column whose Monday falls in that month
        int lastLabelEnd = Integer.MIN_VALUE;
        for (int week = firstWeek; week < weeks; week++) {
            LocalDate monday = heatmap.firstDay().plusWeeks(week);
            int x = gridLeft + (week - firstWeek) * step;
            String month = monday.format(MONTH);
            if (monday.getDayOfMonth() <= 7 && x >= lastLabelEnd + 6) {
                g.drawString(month, x, area.y + metrics.getAscent());
                lastLabelEnd = x + metrics.stringWidth(month);
            }
        }

        // one square per day; the hit area includes the gap so small squares are easy to point at
        for (int i = firstWeek * 7; i < days.size(); i++) {
            HeatmapDay day = days.get(i);
            int x = gridLeft + (i / 7 - firstWeek) * step;
            int y = gridTop + (i % 7) * step;
            g.setColor(ThemeManager.heatmapLevel(day.level()));
            g.fill(new RoundRectangle2D.Double(x, y, cell, cell, 4, 4));
            if (getHoverIndex() == i) {
                outline(g, x, y, cell, Token.TEXT_PRIMARY);
            } else if (day.date().equals(heatmap.today())) {
                outline(g, x, y, cell, Token.TEXT_SECONDARY);
            }
            addHitArea(new Rectangle2D.Double(x - gap / 2.0, y - gap / 2.0, step, step), tooltip(day), i);
        }
        paintLegend(g, metrics, area.x, gridRight, gridTop + 7 * step - gap + 14, cell);
    }

    /** "Today" key on the left; "Less [5 shades] More" on the right, ending under the last week. */
    private void paintLegend(Graphics2D g, FontMetrics metrics, int left, int right, int top, int cell) {
        int textY = top + (cell + metrics.getAscent()) / 2 - 1;
        g.setColor(ThemeManager.heatmapLevel(0));
        g.fill(new RoundRectangle2D.Double(left, top, cell, cell, 4, 4));
        outline(g, left, top, cell, Token.TEXT_SECONDARY);
        g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
        g.drawString("Today", left + cell + 6, textY);

        int x = right - metrics.stringWidth("More");
        g.drawString("More", x, textY);
        x -= 6;
        for (int level = ActivityHeatmap.LEVELS; level >= 0; level--) {
            x -= cell;
            g.setColor(ThemeManager.heatmapLevel(level));
            g.fill(new RoundRectangle2D.Double(x, top, cell, cell, 4, 4));
            addHitArea(new Rectangle2D.Double(x - 1, top - 1, cell + 2, cell + 2), legendTooltip(level),
                    heatmap.days().size() + level);
            x -= 3;
        }
        g.setColor(ThemeManager.color(Token.TEXT_SECONDARY));
        g.drawString("Less", x - 3 - metrics.stringWidth("Less"), textY);
    }

    /** A 1px ring just outside the square, inside the gap, so the square's shade stays readable. */
    private static void outline(Graphics2D g, int x, int y, int cell, Token color) {
        g.setColor(ThemeManager.color(color));
        g.setStroke(new BasicStroke(1f));
        g.draw(new RoundRectangle2D.Double(x - 0.5, y - 0.5, cell + 1, cell + 1, 5, 5));
    }

    // ================================================================ text and clicks

    private String tooltip(HeatmapDay day) {
        String date = day.date().format(DateUtil.LONG);
        if (day.completedCount() == 0) {
            return date + " \u00B7 No completed activities";
        }
        return date + " \u00B7 " + activities(day.completedCount()) + " completed ("
                + DateUtil.formatMinutes(day.completedMinutes()) + ")" + (dayListener != null ? " \u00B7 click to view" : "");
    }

    private String legendTooltip(int level) {
        if (level == 0) {
            return "No completed activities";
        }
        int low = heatmap.lowestCount(level);
        int high = heatmap.highestCount(level);
        return (low == high ? activities(low) : low + "\u2013" + high + " activities") + " completed in a day";
    }

    private static String activities(int count) {
        return count + (count == 1 ? " activity" : " activities");
    }

    /** The day under the point if it can be opened (it has completed activities), otherwise null. */
    private HeatmapDay clickableDayAt(Point point) {
        if (heatmap == null || dayListener == null) {
            return null;
        }
        int index = indexAt(point);
        if (index < 0 || index >= heatmap.days().size()) {
            return null;
        }
        HeatmapDay day = heatmap.days().get(index);
        return day.completedCount() > 0 ? day : null;
    }
}
