package momentum.util;

import static momentum.TestData.activity;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;
import java.util.List;
import java.util.Random;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Priority;
import momentum.util.SortUtil.SortField;

class SortUtilTest {

    private static final LocalDate D = LocalDate.of(2026, 12, 10);

    private static List<Integer> ids(List<Activity> list) {
        List<Integer> ids = new ArrayList<>();
        for (Activity a : list) {
            ids.add(a.getId());
        }
        return ids;
    }

    @Test
    @DisplayName("TC-SORT-01 Merge sort of an empty list returns an empty list")
    @TestSpec(input = "Empty list",
            expected = "Empty list")
    void emptyList() {
        assertTrue(SortUtil.mergeSort(new ArrayList<Integer>(), Comparator.naturalOrder()).isEmpty());
    }

    @Test
    @DisplayName("TC-SORT-02 Merge sort of a single element returns that element")
    @TestSpec(input = "[7]",
            expected = "[7]")
    void singleElement() {
        assertEquals(List.of(7), SortUtil.mergeSort(List.of(7), Comparator.naturalOrder()));
    }

    @Test
    @DisplayName("TC-SORT-03 Already sorted data stays in the same order")
    @TestSpec(input = "[1, 2, 3, 4, 5, 6, 7, 8] (already ascending)",
            expected = "Same order")
    void alreadySorted() {
        List<Integer> sorted = List.of(1, 2, 3, 4, 5, 6, 7, 8);
        assertEquals(sorted, SortUtil.mergeSort(sorted, Comparator.naturalOrder()));
    }

    @Test
    @DisplayName("TC-SORT-04 Reverse-sorted data is put into ascending order")
    @TestSpec(input = "[7, 6, 5, 4, 3, 2, 1]",
            expected = "[1, 2, 3, 4, 5, 6, 7]")
    void reverseSorted() {
        assertEquals(List.of(1, 2, 3, 4, 5, 6, 7), SortUtil.mergeSort(List.of(7, 6, 5, 4, 3, 2, 1), Comparator.naturalOrder()));
    }

    @Test
    @DisplayName("TC-SORT-05 Duplicate values keep their original relative order (stable)")
    @TestSpec(input = "Durations 30, 10, 30, 10, 30 (IDs 1-5), ascending",
            expected = "IDs 2, 4, 1, 3, 5 (equal durations keep their input order)")
    void duplicatesAreStable() {
        List<Activity> input = List.of(
                activity(1, "A", D, 30), activity(2, "B", D, 10),
                activity(3, "C", D, 30), activity(4, "D", D, 10), activity(5, "E", D, 30));
        List<Activity> sorted = SortUtil.sortActivities(input, SortField.DURATION, true);
        assertEquals(List.of(2, 4, 1, 3, 5), ids(sorted));
    }

    @Test
    @DisplayName("TC-SORT-06 Sort by date ascending and descending")
    @TestSpec(input = "Dates D+2, D-3, D (IDs 1-3)",
            expected = "Ascending IDs 2, 3, 1; descending 1, 3, 2")
    void byDateBothDirections() {
        List<Activity> input = List.of(
                activity(1, "A", D.plusDays(2), 5), activity(2, "B", D.minusDays(3), 5),
                activity(3, "C", D, 5));
        assertEquals(List.of(2, 3, 1), ids(SortUtil.sortActivities(input, SortField.DATE, true)));
        assertEquals(List.of(1, 3, 2), ids(SortUtil.sortActivities(input, SortField.DATE, false)));
    }

    @Test
    @DisplayName("TC-SORT-07 Sort by duration ascending and descending")
    @TestSpec(input = "Durations 45, 0, 120 (IDs 1-3)",
            expected = "Ascending IDs 2, 1, 3; descending 3, 1, 2")
    void byDurationBothDirections() {
        List<Activity> input = List.of(
                activity(1, "A", D, 45), activity(2, "B", D, 0), activity(3, "C", D, 120));
        assertEquals(List.of(2, 1, 3), ids(SortUtil.sortActivities(input, SortField.DURATION, true)));
        assertEquals(List.of(3, 1, 2), ids(SortUtil.sortActivities(input, SortField.DURATION, false)));
    }

    @Test
    @DisplayName("TC-SORT-08 Sort by priority orders Low < Medium < High")
    @TestSpec(input = "Priorities High, Low, Medium (IDs 1-3)",
            expected = "Ascending IDs 2, 3, 1; descending 1, 3, 2")
    void byPriority() {
        List<Activity> input = List.of(
                activity(1, "A", D, 5, Priority.HIGH, ActivityStatus.PLANNED),
                activity(2, "B", D, 5, Priority.LOW, ActivityStatus.PLANNED),
                activity(3, "C", D, 5, Priority.MEDIUM, ActivityStatus.PLANNED));
        assertEquals(List.of(2, 3, 1), ids(SortUtil.sortActivities(input, SortField.PRIORITY, true)));
        assertEquals(List.of(1, 3, 2), ids(SortUtil.sortActivities(input, SortField.PRIORITY, false)));
    }

    @Test
    @DisplayName("TC-SORT-09 Sorting returns a new list and leaves the master list unchanged")
    @TestSpec(input = "List [3, 1, 2]",
            expected = "Result [1, 2, 3]; input still [3, 1, 2]; result is a different list")
    void doesNotModifyInput() {
        List<Integer> input = new ArrayList<>(Arrays.asList(3, 1, 2));
        List<Integer> result = SortUtil.mergeSort(input, Comparator.naturalOrder());
        assertEquals(List.of(3, 1, 2), input);
        assertEquals(List.of(1, 2, 3), result);
        assertNotSame(input, result);
    }

    @Test
    @DisplayName("TC-SORT-10 Merge sort matches a reference sort on 5,000 random values")
    @TestSpec(input = "5,000 random integers (seed 42)",
            expected = "Same order as the library sort, used only as a test oracle")
    void randomAgainstReference() {
        Random random = new Random(42);
        List<Integer> data = new ArrayList<>();
        for (int i = 0; i < 5000; i++) {
            data.add(random.nextInt(1000) - 500);
        }
        List<Integer> expected = new ArrayList<>(data);
        Collections.sort(expected); // the library sort is used ONLY as a test oracle
        assertEquals(expected, SortUtil.mergeSort(data, Comparator.naturalOrder()));
    }

    @Test
    @DisplayName("TC-SORT-11 Title order ignores case and surrounding spaces")
    @TestSpec(input = "Titles 'banana', 'Apple', '  cherry'",
            expected = "Apple, banana, cherry (IDs 2, 1, 3)")
    void titleOrderIgnoresCase() {
        List<Activity> input = List.of(activity(1, "banana", D, 5), activity(2, "Apple", D, 5),
                activity(3, "  cherry", D, 5));
        assertEquals(List.of(2, 1, 3), ids(SortUtil.mergeSort(input, SortUtil.BY_TITLE)));
    }
}
