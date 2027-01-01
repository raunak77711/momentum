package momentum.controller;

import momentum.model.ActivityStatus;
import momentum.util.SearchUtil.ExactField;
import momentum.util.SearchUtil.PartialField;
import momentum.util.SortUtil.SortField;

/**
 * Everything the activity table can be filtered, searched and sorted by.
 *
 * @param searchText   text to search for; blank means "no search"
 * @param mode         EXACT (binary search) or PARTIAL (linear search)
 * @param exactField   field for exact search (title or date)
 * @param partialField field for partial search (all, title, description or date)
 * @param categoryId   only this category, or 0 for all categories
 * @param status       only this status, or null for all statuses
 * @param sortField    field the results are merge-sorted by
 * @param ascending    sort direction
 */
public record ActivityQuery(String searchText, SearchMode mode, ExactField exactField, PartialField partialField,
                            int categoryId, ActivityStatus status, SortField sortField, boolean ascending) {

    /** Exact matching uses binary search; partial matching uses linear search. */
    public enum SearchMode {
        EXACT("Exact match"),
        PARTIAL("Contains");

        private final String label;

        SearchMode(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** No search and no filters, newest date first. */
    public static ActivityQuery showAll() {
        return new ActivityQuery("", SearchMode.PARTIAL, ExactField.TITLE, PartialField.ALL, 0, null,
                SortField.DATE, false);
    }

    public boolean hasSearch() {
        return searchText != null && !searchText.isBlank();
    }
}
