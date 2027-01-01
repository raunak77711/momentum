package momentum.util;

import static momentum.TestData.activity;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;
import momentum.model.Activity;
import momentum.util.SearchUtil.PartialField;

class SearchUtilTest {

    private static final LocalDate D = LocalDate.of(2026, 12, 10);

    private static List<Integer> ids(List<Activity> list) {
        List<Integer> ids = new ArrayList<>();
        for (Activity a : list) {
            ids.add(a.getId());
        }
        return ids;
    }

    private static List<Activity> sample() {
        List<Activity> list = new ArrayList<>();
        list.add(activity(1, "Read chapter 4", D, 30));
        list.add(activity(2, "Morning run", D.minusDays(1), 40));
        list.add(activity(3, "morning RUN", D.minusDays(5), 25));
        list.add(activity(4, "Write report", D, 90));
        list.add(activity(5, "Algorithms revision", D.plusDays(2), 60));
        list.add(activity(6, "Morning run", D.plusDays(3), 35));
        return list;
    }

    @Test
    @DisplayName("TC-SRCH-01 Binary search by title finds an exact match ignoring case")
    @TestSpec(input = "6 activities sorted by title; query 'WRITE REPORT'",
            expected = "Only ID 4 ('Write report')")
    void binaryTitleSingle() {
        List<Activity> sorted = SortUtil.mergeSort(sample(), SearchUtil.TITLE_ORDER);
        assertEquals(List.of(4), ids(SearchUtil.binarySearchByTitle(sorted, "WRITE REPORT")));
    }

    @Test
    @DisplayName("TC-SRCH-02 Binary search returns ALL records with the same title")
    @TestSpec(input = "Query '  morning run '; three titles differ only in letter case",
            expected = "All three matches (IDs 2, 3, 6)")
    void binaryTitleDuplicates() {
        List<Activity> sorted = SortUtil.mergeSort(sample(), SearchUtil.TITLE_ORDER);
        List<Integer> found = ids(SearchUtil.binarySearchByTitle(sorted, "  morning run "));
        assertEquals(3, found.size());
        assertTrue(found.containsAll(List.of(2, 3, 6)));
    }

    @Test
    @DisplayName("TC-SRCH-03 Binary search for a missing title returns no results")
    @TestSpec(input = "Query 'Morning' (only the start of a title)",
            expected = "No results (exact match only)")
    void binaryTitleMissing() {
        List<Activity> sorted = SortUtil.mergeSort(sample(), SearchUtil.TITLE_ORDER);
        assertTrue(SearchUtil.binarySearchByTitle(sorted, "Morning").isEmpty());
    }

    @Test
    @DisplayName("TC-SRCH-04 Binary search on an empty list returns no results")
    @TestSpec(input = "Empty list; title 'anything' and a date",
            expected = "No results and no exception")
    void binaryEmpty() {
        assertTrue(SearchUtil.binarySearchByTitle(new ArrayList<>(), "anything").isEmpty());
        assertTrue(SearchUtil.binarySearchByDate(new ArrayList<>(), D).isEmpty());
    }

    @Test
    @DisplayName("TC-SRCH-05 Binary search by date returns every activity on that date")
    @TestSpec(input = "List sorted by date; search 2026-12-10, then a date 100 days later",
            expected = "IDs 1 and 4; then no results")
    void binaryDate() {
        List<Activity> sorted = SortUtil.mergeSort(sample(), SearchUtil.DATE_ORDER);
        assertEquals(List.of(1, 4), ids(SearchUtil.binarySearchByDate(sorted, D)));
        assertTrue(SearchUtil.binarySearchByDate(sorted, D.plusDays(100)).isEmpty());
    }

    @Test
    @DisplayName("TC-SRCH-06 Binary search finds the first and last elements")
    @TestSpec(input = "'Algorithms revision' (first after sorting) and 'Write report' (last)",
            expected = "ID 5 and ID 4")
    void binaryBoundaries() {
        List<Activity> sorted = SortUtil.mergeSort(sample(), SearchUtil.TITLE_ORDER);
        assertEquals(List.of(5), ids(SearchUtil.binarySearchByTitle(sorted, "Algorithms revision")));
        assertEquals(List.of(4), ids(SearchUtil.binarySearchByTitle(sorted, "Write report")));
    }

    @Test
    @DisplayName("TC-SRCH-07 Lower and upper bound mark the range of equal keys")
    @TestSpec(input = "[1, 3, 3, 3, 5, 8]; keys 3, 4 and 9",
            expected = "Key 3: lower 1, upper 4; key 4: 4 and 4; key 9: lower 6")
    void bounds() {
        List<Integer> sorted = List.of(1, 3, 3, 3, 5, 8);
        assertEquals(1, SearchUtil.lowerBound(sorted, 3, x -> x, Integer::compare));
        assertEquals(4, SearchUtil.upperBound(sorted, 3, x -> x, Integer::compare));
        assertEquals(4, SearchUtil.lowerBound(sorted, 4, x -> x, Integer::compare));
        assertEquals(4, SearchUtil.upperBound(sorted, 4, x -> x, Integer::compare));
        assertEquals(6, SearchUtil.lowerBound(sorted, 9, x -> x, Integer::compare));
    }

    @Test
    @DisplayName("TC-SRCH-08 Classic binary search returns -1 when the key is absent")
    @TestSpec(input = "[2, 4, 6, 8, 10]; keys 8 and 5; empty list",
            expected = "Index 3; -1; -1")
    void classicBinarySearch() {
        List<Integer> sorted = List.of(2, 4, 6, 8, 10);
        assertEquals(3, SearchUtil.binarySearch(sorted, 8, x -> x, Integer::compare));
        assertEquals(-1, SearchUtil.binarySearch(sorted, 5, x -> x, Integer::compare));
        assertEquals(-1, SearchUtil.binarySearch(new ArrayList<Integer>(), 5, x -> x, Integer::compare));
    }

    @Test
    @DisplayName("TC-SRCH-09 Linear search matches part of a title, ignoring case")
    @TestSpec(input = "Query 'RUN' in titles",
            expected = "IDs 2, 3, 6")
    void linearTitle() {
        assertEquals(List.of(2, 3, 6), ids(SearchUtil.linearSearch(sample(), "RUN", PartialField.TITLE)));
    }

    @Test
    @DisplayName("TC-SRCH-10 Linear search matches part of a description")
    @TestSpec(input = "Query 'of write' in descriptions",
            expected = "ID 4")
    void linearDescription() {
        assertEquals(List.of(4), ids(SearchUtil.linearSearch(sample(), "of write", PartialField.DESCRIPTION)));
    }

    @Test
    @DisplayName("TC-SRCH-11 Linear search matches part of a date (year-month)")
    @TestSpec(input = "Query '2027-01' in dates (one activity on 2027-01-02)",
            expected = "ID 7 only")
    void linearDate() {
        List<Activity> list = sample();
        list.add(activity(7, "New year", LocalDate.of(2027, 1, 2), 10));
        assertEquals(List.of(7), ids(SearchUtil.linearSearch(list, "2027-01", PartialField.DATE)));
    }

    @Test
    @DisplayName("TC-SRCH-12 Linear search in All fields checks title, description and date")
    @TestSpec(input = "Query 'algorithm', then '2026-12-10', in all fields",
            expected = "ID 5; then IDs 1 and 4")
    void linearAll() {
        assertEquals(List.of(5), ids(SearchUtil.linearSearch(sample(), "algorithm", PartialField.ALL)));
        assertEquals(List.of(1, 4), ids(SearchUtil.linearSearch(sample(), "2026-12-10", PartialField.ALL)));
    }

    @Test
    @DisplayName("TC-SRCH-13 Linear search with a blank query returns every record")
    @TestSpec(input = "Query of spaces only",
            expected = "All 6 records")
    void linearBlank() {
        assertEquals(6, SearchUtil.linearSearch(sample(), "   ", PartialField.ALL).size());
    }
}
