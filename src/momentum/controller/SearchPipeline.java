package momentum.controller;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.function.Function;

import momentum.controller.ActivityQuery.SearchMode;
import momentum.model.Activity;
import momentum.util.SearchUtil;
import momentum.util.SortUtil;
import momentum.util.Validator;

/**
 * Search and sort steps shared by the Activities page and the Admin Console's Activity
 * Records page: binary search (exact) or linear search (partial), then merge sort. It works
 * on any item that contains an activity and always on copies, so stored lists keep their order.
 */
final class SearchPipeline {

    private SearchPipeline() {
    }

    /**
     * @param filtered   the items left after filtering
     * @param activityOf how to get the activity out of an item
     * @param query      what to search for and how to sort
     * @param total      number of items before filtering (only passed on to the result)
     * @throws momentum.util.ValidationException if an exact date search is not a valid date
     */
    static <T> QueryResult<T> run(List<T> filtered, Function<T, Activity> activityOf, ActivityQuery query,
                                  int total) {
        List<T> matches = filtered;
        String algorithm = null;
        long preprocess = 0;
        long search = 0;
        if (query.hasSearch()) {
            String text = query.searchText().trim();
            if (query.mode() == SearchMode.EXACT) {
                algorithm = "Binary search";
                if (query.exactField() == SearchUtil.ExactField.DATE) {
                    LocalDate date = Validator.parseDate(text, "search", "Search date");
                    long start = System.nanoTime();
                    List<T> sorted = SortUtil.mergeSort(filtered,
                            Comparator.comparing(activityOf, SearchUtil.DATE_ORDER));
                    preprocess = System.nanoTime() - start;
                    start = System.nanoTime();
                    matches = SearchUtil.binarySearchAll(sorted, date, activityOf.andThen(SearchUtil.DATE_KEY),
                            Comparator.<LocalDate>naturalOrder());
                    search = System.nanoTime() - start;
                } else {
                    long start = System.nanoTime();
                    List<T> sorted = SortUtil.mergeSort(filtered,
                            Comparator.comparing(activityOf, SearchUtil.TITLE_ORDER));
                    preprocess = System.nanoTime() - start;
                    start = System.nanoTime();
                    matches = SearchUtil.binarySearchAll(sorted, text, activityOf.andThen(SearchUtil.TITLE_KEY),
                            SearchUtil.TITLE_KEY_ORDER);
                    search = System.nanoTime() - start;
                }
            } else {
                algorithm = "Linear search";
                long start = System.nanoTime();
                matches = SearchUtil.linearSearch(filtered, activityOf, text, query.partialField());
                search = System.nanoTime() - start;
            }
        }

        Comparator<Activity> order = query.sortField().getComparator();
        long start = System.nanoTime();
        List<T> rows = SortUtil.mergeSort(matches,
                Comparator.comparing(activityOf, query.ascending() ? order : order.reversed()));
        long sort = System.nanoTime() - start;
        return new QueryResult<>(rows, total, filtered.size(), algorithm, preprocess, search, sort);
    }
}
