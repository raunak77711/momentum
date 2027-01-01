package momentum.controller;

import momentum.model.ActivityStatus;
import momentum.model.Priority;

/**
 * The raw values typed into the activity form. Text fields stay as text so that the
 * controller can validate them and report exactly what is wrong.
 *
 * @param title        activity title as typed
 * @param description  optional description (may contain line breaks)
 * @param categoryId   id of the chosen category, or 0 if none was chosen
 * @param dateText     date as typed, expected YYYY-MM-DD
 * @param durationText duration in minutes as typed
 * @param priority     chosen priority (null if none)
 * @param status       chosen status (null if none)
 * @param goalId       linked goal id, or 0 for no goal
 */
public record ActivityForm(String title, String description, int categoryId, String dateText,
                           String durationText, Priority priority, ActivityStatus status, int goalId) {
}
