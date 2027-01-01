package momentum.model;

/**
 * An activity together with the account it belongs to. Activity numbers are only unique
 * inside one account, so the Admin Console always identifies a record by owner and number.
 *
 * @param owner        username of the account that owns the record
 * @param activity     the record itself (the same object the owner's Workspace holds)
 * @param categoryName name of its category in the owner's list
 */
public record ActivityRecord(String owner, Activity activity, String categoryName) {

    /** True when this is the record with the given owner and number. */
    public boolean is(String username, int activityId) {
        return owner.equals(username) && activity.getId() == activityId;
    }
}
