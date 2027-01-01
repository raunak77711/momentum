package momentum.model;

/**
 * Usage of one category.
 *
 * @param categoryId       the category's id
 * @param name             category name
 * @param activityCount    number of activities in the category (any status)
 * @param completedMinutes minutes of completed activities in the category
 */
public record CategoryStat(int categoryId, String name, int activityCount, int completedMinutes) {
}
