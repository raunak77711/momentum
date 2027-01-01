package momentum.model;

import java.time.LocalDate;

/**
 * One square of the Dashboard's activity heatmap: a single calendar day.
 *
 * @param date             the day
 * @param completedCount   completed activities dated on this day
 * @param completedMinutes total duration of those completed activities
 * @param level            shade from 0 (nothing completed) to {@link ActivityHeatmap#LEVELS} (busiest)
 */
public record HeatmapDay(LocalDate date, int completedCount, int completedMinutes, int level) {
}
