package momentum.model;

import java.time.LocalDate;
import java.util.List;

/**
 * Completed activities per day over the last year, for the Dashboard's activity heatmap
 * (one square per day, one column per Monday-to-Sunday week, darker = more completed).
 * Calculated by DashboardController from the stored records each time it is requested.
 * <p>
 * <b>Shades.</b> A day's level is the quarter of the {@link #scale() scale} its count falls in:
 * {@code level = ceil(count * 4 / scale)}, where the scale is the busiest day's count but never
 * less than 4. So the busiest day is always the darkest shade, and while no day has more than
 * four completed activities each extra activity is one shade darker (1 activity = level 1).
 *
 * @param firstDay       Monday of the first (oldest) week shown
 * @param today          the last day shown
 * @param days           one entry per day from {@code firstDay} to {@code today}, oldest first
 * @param totalCompleted completed activities in the period
 * @param activeDays     days with at least one completed activity
 * @param currentStreak  consecutive active days ending today, or ending yesterday while
 *                       nothing has been completed today yet
 * @param longestStreak  the longest run of consecutive active days in the period
 * @param busiestCount   the highest number of activities completed on one day
 */
public record ActivityHeatmap(
        LocalDate firstDay,
        LocalDate today,
        List<HeatmapDay> days,
        int totalCompleted,
        int activeDays,
        int currentStreak,
        int longestStreak,
        int busiestCount) {

    /** Number of weeks (columns) shown: this week and the 52 before it. */
    public static final int WEEKS = 53;

    /** Number of shades for active days; level 0 means nothing was completed. */
    public static final int LEVELS = 4;

    /** The count that maps to the darkest shade: the busiest day, but at least {@link #LEVELS}. */
    public int scale() {
        return scaleFor(busiestCount);
    }

    /** Number of week columns needed for {@link #days()}. */
    public int weekCount() {
        return (days.size() + 6) / 7;
    }

    /** Smallest completed count drawn with this level (level 1 to {@link #LEVELS}). */
    public int lowestCount(int level) {
        return (level - 1) * scale() / LEVELS + 1;
    }

    /** Largest completed count drawn with this level (level 1 to {@link #LEVELS}). */
    public int highestCount(int level) {
        return level * scale() / LEVELS;
    }

    /** See the class comment: the busiest day's count, never below {@link #LEVELS}. */
    public static int scaleFor(int busiestCount) {
        return Math.max(busiestCount, LEVELS);
    }

    /** Shade for a day: 0 when nothing was completed, otherwise 1 to {@link #LEVELS}. */
    public static int levelFor(int completedCount, int scale) {
        if (completedCount <= 0) {
            return 0;
        }
        int level = (int) Math.ceil(completedCount * (double) LEVELS / scale);
        return Math.min(LEVELS, level);
    }
}
