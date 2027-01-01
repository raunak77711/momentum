package momentum.model;

/**
 * One bar in the productive-time chart.
 *
 * @param label   short axis label, e.g. "Mon", "14 Dec" or "Nov"
 * @param detail  full period name used in the tooltip, e.g. "Monday 14 Dec 2026"
 * @param minutes completed minutes in that period
 * @param current true for the period that contains today (drawn with emphasis)
 */
public record ChartPoint(String label, String detail, int minutes, boolean current) {
}
