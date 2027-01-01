package momentum.model;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collections;
import java.util.LinkedList;
import java.util.List;
import java.util.Objects;

/**
 * A personal goal made of ordered milestones.
 * <p>
 * Milestones are kept in a {@link LinkedList} because the main operations on them are
 * ordered insertions, removals and moves (rearranging steps). The list is small, and a
 * linked list expresses "an ordered chain of steps" directly. Progress is never stored:
 * it is calculated from the milestones every time it is needed, so it cannot go stale.
 */
public class Goal {

    private final int id;
    private String title;
    private String description;
    private LocalDate targetDate;
    private final LocalDateTime createdAt;
    private boolean sample;
    private final LinkedList<Milestone> milestones = new LinkedList<>();

    public Goal(int id, String title, String description, LocalDate targetDate,
                LocalDateTime createdAt, boolean sample) {
        this.id = id;
        this.title = title;
        this.description = description == null ? "" : description;
        this.targetDate = targetDate;
        this.createdAt = createdAt;
        this.sample = sample;
    }

    // ---------------------------------------------------------------- milestones (LinkedList)

    /** Read-only view of the milestones in order; change them through the methods below. */
    public List<Milestone> getMilestones() {
        return Collections.unmodifiableList(milestones);
    }

    /** Appends a milestone at the end of the chain - O(1) on a LinkedList. */
    public void addMilestone(Milestone milestone) {
        milestones.addLast(milestone);
    }

    /** Inserts a milestone at a position (0 = first). Positions past the end append. */
    public void insertMilestone(int index, Milestone milestone) {
        int safeIndex = Math.max(0, Math.min(index, milestones.size()));
        milestones.add(safeIndex, milestone);
    }

    /** Removes and returns the milestone at the given position. */
    public Milestone removeMilestone(int index) {
        return milestones.remove(index);
    }

    /**
     * Moves a milestone from one position to another (rearrangement):
     * unlink it from its old position, then link it in at the new one.
     */
    public void moveMilestone(int fromIndex, int toIndex) {
        if (fromIndex == toIndex) {
            return;
        }
        Milestone moving = milestones.remove(fromIndex);
        milestones.add(toIndex, moving);
    }

    /** Finds a milestone's position by id using a traversal; returns -1 if it is not found. */
    public int indexOfMilestone(int milestoneId) {
        int index = 0;
        for (Milestone milestone : milestones) {
            if (milestone.getId() == milestoneId) {
                return index;
            }
            index++;
        }
        return -1;
    }

    public Milestone findMilestone(int milestoneId) {
        int index = indexOfMilestone(milestoneId);
        return index < 0 ? null : milestones.get(index);
    }

    public int getMilestoneCount() {
        return milestones.size();
    }

    /** Traverses the list and counts the completed milestones. */
    public int countCompletedMilestones() {
        int completed = 0;
        for (Milestone milestone : milestones) {
            if (milestone.isCompleted()) {
                completed++;
            }
        }
        return completed;
    }

    /**
     * Progress from 0 to 100, rounded to the nearest whole percent.
     * A goal with no milestones has nothing completed yet, so its progress is 0
     * (this also avoids dividing by zero).
     */
    public int getProgressPercent() {
        int total = milestones.size();
        if (total == 0) {
            return 0;
        }
        return (int) Math.round(countCompletedMilestones() * 100.0 / total);
    }

    /** A goal is completed only when it has milestones and every one of them is done. */
    public boolean isCompleted() {
        return !milestones.isEmpty() && countCompletedMilestones() == milestones.size();
    }

    // ---------------------------------------------------------------- plain fields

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

    public LocalDate getTargetDate() {
        return targetDate;
    }

    public void setTargetDate(LocalDate targetDate) {
        this.targetDate = targetDate;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public boolean isSample() {
        return sample;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Goal)) {
            return false;
        }
        return id == ((Goal) other).id;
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
