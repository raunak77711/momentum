package momentum.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Objects;

/**
 * One activity record: the main entity that users create, read, update and delete.
 * <p>
 * The id and creation time never change after construction. Two Activity objects are
 * equal when they have the same id, which lets the undo stack keep independent copies
 * ("snapshots") of a record while still recognising which record they belong to.
 */
public class Activity {

    /** Value stored in {@link #goalId} when the activity is not linked to a goal. */
    public static final int NO_GOAL = 0;

    private final int id;
    private String title;
    private String description;
    private int categoryId;
    private LocalDate date;
    private int durationMinutes;
    private Priority priority;
    private ActivityStatus status;
    private int goalId;
    private final LocalDateTime createdAt;
    private boolean sample;

    public Activity(int id, String title, String description, int categoryId, LocalDate date,
                    int durationMinutes, Priority priority, ActivityStatus status, int goalId,
                    LocalDateTime createdAt, boolean sample) {
        this.id = id;
        this.title = title;
        this.description = description == null ? "" : description;
        this.categoryId = categoryId;
        this.date = date;
        this.durationMinutes = durationMinutes;
        this.priority = priority;
        this.status = status;
        this.goalId = goalId;
        this.createdAt = createdAt;
        this.sample = sample;
    }

    /** Returns an independent copy with identical field values (used for undo snapshots). */
    public Activity copy() {
        return new Activity(id, title, description, categoryId, date, durationMinutes,
                priority, status, goalId, createdAt, sample);
    }

    /**
     * Copies the editable fields from another activity into this one. The id, creation
     * time and sample flag are kept, so references held by the recent-activity queue stay valid.
     */
    public void copyDetailsFrom(Activity other) {
        this.title = other.title;
        this.description = other.description;
        this.categoryId = other.categoryId;
        this.date = other.date;
        this.durationMinutes = other.durationMinutes;
        this.priority = other.priority;
        this.status = other.status;
        this.goalId = other.goalId;
    }

    public boolean isCompleted() {
        return status == ActivityStatus.COMPLETED;
    }

    public boolean hasGoal() {
        return goalId != NO_GOAL;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public String getDescription() {
        return description;
    }

    public void setDescription(String description) {
        this.description = description == null ? "" : description;
    }

    public int getCategoryId() {
        return categoryId;
    }

    public void setCategoryId(int categoryId) {
        this.categoryId = categoryId;
    }

    public LocalDate getDate() {
        return date;
    }

    public void setDate(LocalDate date) {
        this.date = date;
    }

    public int getDurationMinutes() {
        return durationMinutes;
    }

    public void setDurationMinutes(int durationMinutes) {
        this.durationMinutes = durationMinutes;
    }

    public Priority getPriority() {
        return priority;
    }

    public void setPriority(Priority priority) {
        this.priority = priority;
    }

    public ActivityStatus getStatus() {
        return status;
    }

    public void setStatus(ActivityStatus status) {
        this.status = status;
    }

    public int getGoalId() {
        return goalId;
    }

    public void setGoalId(int goalId) {
        this.goalId = goalId;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    /** True for the demonstration records that are seeded once for a new account. */
    public boolean isSample() {
        return sample;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Activity)) {
            return false;
        }
        return id == ((Activity) other).id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    @Override
    public String toString() {
        return title;
    }
}
