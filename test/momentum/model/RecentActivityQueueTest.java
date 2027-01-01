package momentum.model;

import static momentum.TestData.activity;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;

class RecentActivityQueueTest {

    private static final LocalDate D = LocalDate.of(2026, 12, 10);

    private static List<Integer> ids(List<Activity> list) {
        List<Integer> ids = new ArrayList<>();
        for (Activity a : list) {
            ids.add(a.getId());
        }
        return ids;
    }

    @Test
    @DisplayName("TC-QUE-01 Queue keeps at most five entries and evicts the oldest (FIFO)")
    @TestSpec(input = "Add activities 1 to 6",
            expected = "Size 5; oldest first 2-6; newest first 6-2")
    void capacityAndFifo() {
        RecentActivityQueue queue = new RecentActivityQueue();
        for (int id = 1; id <= 6; id++) {
            queue.add(activity(id, "A" + id, D, 10));
        }
        assertEquals(5, queue.size());
        assertEquals(List.of(2, 3, 4, 5, 6), ids(queue.oldestFirst()));
        assertEquals(List.of(6, 5, 4, 3, 2), ids(queue.newestFirst()));
    }

    @Test
    @DisplayName("TC-QUE-02 Rebuild after a deletion brings back the next newest record")
    @TestSpec(input = "7 activities; delete ID 5; rebuild",
            expected = "2, 3, 4, 6, 7")
    void rebuildAfterDelete() {
        List<Activity> all = new ArrayList<>();
        RecentActivityQueue queue = new RecentActivityQueue();
        for (int id = 1; id <= 7; id++) {
            Activity a = activity(id, "A" + id, D, 10);
            all.add(a);
            queue.add(a);
        }
        Activity removed = all.remove(4); // id 5
        assertTrue(queue.remove(removed));
        queue.rebuild(all);
        assertEquals(List.of(2, 3, 4, 6, 7), ids(queue.oldestFirst()));
    }

    @Test
    @DisplayName("TC-QUE-03 Restore keeps saved order and still enforces the capacity")
    @TestSpec(input = "Restore 7 saved entries",
            expected = "3, 4, 5, 6, 7")
    void restore() {
        RecentActivityQueue queue = new RecentActivityQueue();
        List<Activity> saved = new ArrayList<>();
        for (int id = 1; id <= 7; id++) {
            saved.add(activity(id, "A" + id, D, 10));
        }
        queue.restore(saved);
        assertEquals(List.of(3, 4, 5, 6, 7), ids(queue.oldestFirst()));
    }

    @Test
    @DisplayName("TC-QUE-04 Rebuild of fewer than five records keeps them all, newest last")
    @TestSpec(input = "Rebuild from IDs 9 and 3; then from an empty list",
            expected = "3, 9; then empty")
    void rebuildSmall() {
        RecentActivityQueue queue = new RecentActivityQueue();
        queue.rebuild(List.of(activity(9, "x", D, 1), activity(3, "y", D, 1)));
        assertEquals(List.of(3, 9), ids(queue.oldestFirst()));
        queue.rebuild(new ArrayList<>());
        assertEquals(0, queue.size());
    }
}
