package momentum.model;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;

class GoalTest {

    private static Goal goal() {
        return new Goal(1, "Goal", "", LocalDate.of(2027, 1, 1), LocalDateTime.of(2026, 12, 1, 9, 0), false);
    }

    private static List<String> titles(Goal goal) {
        List<String> titles = new ArrayList<>();
        for (Milestone m : goal.getMilestones()) {
            titles.add(m.getTitle());
        }
        return titles;
    }

    @Test
    @DisplayName("TC-GOAL-01 A goal with zero milestones has 0% progress and is not completed")
    @TestSpec(input = "Goal without milestones",
            expected = "0% and not completed")
    void zeroMilestones() {
        Goal goal = goal();
        assertEquals(0, goal.getProgressPercent());
        assertFalse(goal.isCompleted());
    }

    @Test
    @DisplayName("TC-GOAL-02 LinkedList insertion at the end and at a position")
    @TestSpec(input = "Add A, C; insert B at index 1; insert Start at index 0",
            expected = "Start, A, B, C")
    void insertion() {
        Goal goal = goal();
        goal.addMilestone(new Milestone(1, "A", false));
        goal.addMilestone(new Milestone(2, "C", false));
        goal.insertMilestone(1, new Milestone(3, "B", false));
        goal.insertMilestone(0, new Milestone(4, "Start", false));
        assertEquals(List.of("Start", "A", "B", "C"), titles(goal));
    }

    @Test
    @DisplayName("TC-GOAL-03 LinkedList removal and rearrangement")
    @TestSpec(input = "M1-M4: move M4 to the front and back; remove index 1",
            expected = "M4, M1, M2, M3; M1-M4; M1, M3, M4; index of M4 is 2, of M2 is -1")
    void removalAndMove() {
        Goal goal = goal();
        for (int i = 1; i <= 4; i++) {
            goal.addMilestone(new Milestone(i, "M" + i, false));
        }
        goal.moveMilestone(3, 0);            // M4 to the front
        assertEquals(List.of("M4", "M1", "M2", "M3"), titles(goal));
        goal.moveMilestone(0, 3);            // and back to the end
        assertEquals(List.of("M1", "M2", "M3", "M4"), titles(goal));
        assertEquals("M2", goal.removeMilestone(1).getTitle());
        assertEquals(List.of("M1", "M3", "M4"), titles(goal));
        assertEquals(2, goal.indexOfMilestone(4));
        assertEquals(-1, goal.indexOfMilestone(2));
    }

    @Test
    @DisplayName("TC-GOAL-04 Progress is calculated from completed milestones (traversal)")
    @TestSpec(input = "3 milestones completed one at a time",
            expected = "33%, 67%, 100% and completed")
    void progress() {
        Goal goal = goal();
        goal.addMilestone(new Milestone(1, "A", true));
        goal.addMilestone(new Milestone(2, "B", false));
        goal.addMilestone(new Milestone(3, "C", false));
        assertEquals(33, goal.getProgressPercent());
        goal.findMilestone(2).setCompleted(true);
        assertEquals(67, goal.getProgressPercent());
        goal.findMilestone(3).setCompleted(true);
        assertEquals(100, goal.getProgressPercent());
        assertTrue(goal.isCompleted());
    }
}
