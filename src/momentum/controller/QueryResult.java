package momentum.controller;

import java.util.List;

/**
 * Result of a table query, including what the algorithms did so the view can explain it.
 *
 * @param <T>             Activity on the Activities page, ActivityRecord in the Admin Console
 * @param rows            records to display, in sorted order
 * @param totalRecords    all records before filtering
 * @param filteredRecords records left after the filters
 * @param algorithm       "Binary search", "Linear search" or null when nothing was searched
 * @param preprocessNanos time spent sorting the data before a binary search (0 otherwise)
 * @param searchNanos     time spent in the search itself
 * @param sortNanos       time spent merge-sorting the results for display
 */
public record QueryResult<T>(List<T> rows, int totalRecords, int filteredRecords, String algorithm,
                          long preprocessNanos, long searchNanos, long sortNanos) {
}
