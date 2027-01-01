package momentum.model;

import java.time.LocalDateTime;

/**
 * What the Admin Console may know about an account. It has no salt or password hash, so no
 * administrator screen can show them by accident.
 *
 * @param id               account number
 * @param username         login name
 * @param displayName      name chosen by the user
 * @param role             USER or ADMIN
 * @param createdAt        when the account was created
 * @param active           false when the account has been deactivated
 * @param activityCount    number of activity records, or {@link #UNAVAILABLE}
 * @param completedCount   how many of them are completed
 * @param completedMinutes minutes of completed activities
 * @param goalCount        number of goals
 * @param categoryCount    number of categories
 */
public record AccountSummary(int id, String username, String displayName, Role role, LocalDateTime createdAt,
                             boolean active, int activityCount, int completedCount, int completedMinutes,
                             int goalCount, int categoryCount) {

    /** Activity count of an account whose files could not be read. */
    public static final int UNAVAILABLE = -1;

    public boolean isAdmin() {
        return role == Role.ADMIN;
    }

    public boolean recordsAvailable() {
        return activityCount != UNAVAILABLE;
    }
}
