package momentum.model;

import static momentum.TestData.activity;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.Set;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;
import momentum.TestData;

class WorkspaceTest {

    private static final LocalDate D = LocalDate.of(2026, 12, 10);

    @Test
    @DisplayName("TC-DS-01 ArrayList: add, retrieve, modify, remove and traverse activities")
    @TestSpec(input = "Add 3 activities; get, edit and remove one; add up the durations",
            expected = "Retrieval and edit work; removed ID gone; total 50; next ID 4")
    void arrayListOperations() {
        Workspace ws = new Workspace(TestData.user("alice"));
        ws.addActivity(activity(1, "One", D, 10));
        ws.addActivity(activity(2, "Two", D, 20));
        ws.addActivity(activity(3, "Three", D, 30));
        assertEquals("Two", ws.findActivity(2).getTitle());          // retrieval
        ws.findActivity(2).setTitle("Two (edited)");                   // modification
        assertEquals("Two (edited)", ws.getActivities().get(1).getTitle());
        ws.removeActivity(1);                                          // removal
        assertNull(ws.findActivity(1));
        int total = 0;
        for (Activity a : ws.getActivities()) {                        // traversal
            total += a.getDurationMinutes();
        }
        assertEquals(50, total);
        assertEquals(4, ws.takeNextActivityId());                      // ids keep increasing
    }

    @Test
    @DisplayName("TC-DS-02 HashSet stays in step after category add, rename and delete")
    @TestSpec(input = "Add 'Fitness'; rename to 'Sport'; delete it",
            expected = "'  FITNESS ' taken; after rename only 'sport'; empty set after delete")
    void hashSetSync() {
        Workspace ws = new Workspace(TestData.user("alice"));
        Category fitness = new Category(1, "Fitness");
        ws.addCategory(fitness);
        assertTrue(ws.isCategoryNameTaken("  FITNESS "));
        ws.renameCategory(fitness, "Sport");
        assertFalse(ws.isCategoryNameTaken("fitness"));
        assertTrue(ws.isCategoryNameTaken("sport"));
        ws.removeCategory(fitness);
        assertEquals(Set.of(), ws.getCategoryNameSet());
    }

    @Test
    @DisplayName("TC-DS-03 Stack: undo actions come back newest first (LIFO)")
    @TestSpec(input = "Push undo actions for IDs 1 and 2; pop three times",
            expected = "2, then 1, then null")
    void stackOrder() {
        Workspace ws = new Workspace(TestData.user("alice"));
        ws.pushUndo(UndoAction.forCreate(activity(1, "First", D, 5), "Fitness"));
        ws.pushUndo(UndoAction.forCreate(activity(2, "Second", D, 5), "Fitness"));
        assertEquals(2, ws.popUndo().getActivityId());
        assertEquals(1, ws.popUndo().getActivityId());
        assertNull(ws.popUndo());
    }
}
