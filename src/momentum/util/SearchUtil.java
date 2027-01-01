package momentum.util;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.function.Function;

import momentum.model.Activity;

/**
 * Hand-written searching algorithms.
 * <p>
 * <b>Binary search</b> (exact match) works on a list that is already sorted by the
 * searched key. Each step compares the key with the middle element and throws away the
 * half that cannot contain it, so a search takes O(log n) comparisons. Sorting the data
 * first is a separate O(n log n) preprocessing cost. To return <em>every</em> record with
 * an equal key (for example three activities called "Morning run"), two binary searches
 * find the first matching position (lower bound) and the position after the last match
 * (upper bound): O(log n) plus O(k) to copy the k matches.
 * <p>
 * <b>Linear search</b> (partial match) checks every record once: O(n). It is the right
 * tool for "contains" queries because a partial match cannot be found by ordering.
 * <p>
 * The comparator used for sorting and the one used for searching are the same object
 * ({@link #TITLE_ORDER}, {@link #DATE_ORDER}), so both agree on what "equal" means.
 */
public final class SearchUtil {

    /** Fields available for an exact (binary) search. */
    public enum ExactField {
        TITLE("Title"),
        DATE("Date");

        private final String label;

        ExactField(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Fields available for a partial (linear) search. */
    public enum PartialField {
        ALL("All fields"),
        TITLE("Title"),
        DESCRIPTION("Description"),
        DATE("Date");

        private final String label;

        PartialField(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Search key for titles: trimmed title text. */
    public static final Function<Activity, String> TITLE_KEY = activity -> activity.getTitle().trim();

    /** Case-insensitive comparison of title keys. */
    public static final Comparator<String> TITLE_KEY_ORDER = String.CASE_INSENSITIVE_ORDER;

    /** Sort order matching the title search (same key, same comparison). */
    public static final Comparator<Activity> TITLE_ORDER = Comparator.comparing(TITLE_KEY, TITLE_KEY_ORDER);

    /** Search key for dates. */
    public static final Function<Activity, LocalDate> DATE_KEY = Activity::getDate;

    /** Sort order matching the date search. */
    public static final Comparator<Activity> DATE_ORDER = Comparator.comparing(DATE_KEY);

    private SearchUtil() {
    }

    // ================================================================ binary search

    /**
     * Classic binary search: returns the index of <em>an</em> element whose key equals
     * {@code key}, or -1. Shown here for clarity; the app uses the bound versions below
     * so that duplicates are all returned.
     */
    public static <T, K> int binarySearch(List<T> sorted, K key, Function<T, K> keyOf,
                                          Comparator<? super K> comparator) {
        int low = 0;
        int high = sorted.size() - 1;
        while (low <= high) {
            int middle = low + (high - low) / 2;
            int result = comparator.compare(keyOf.apply(sorted.get(middle)), key);
            if (result == 0) {
                return middle;            // found it
            } else if (result < 0) {
                low = middle + 1;         // middle is too small: search the right half
            } else {
                high = middle - 1;        // middle is too large: search the left half
            }
        }
        return -1;
    }

    /** First index whose key is greater than or equal to {@code key} (size() if none). */
    public static <T, K> int lowerBound(List<T> sorted, K key, Function<T, K> keyOf,
                                        Comparator<? super K> comparator) {
        int low = 0;
        int high = sorted.size(); // search the half-open range [low, high)
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (comparator.compare(keyOf.apply(sorted.get(middle)), key) < 0) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /** First index whose key is strictly greater than {@code key} (size() if none). */
    public static <T, K> int upperBound(List<T> sorted, K key, Function<T, K> keyOf,
                                        Comparator<? super K> comparator) {
        int low = 0;
        int high = sorted.size();
        while (low < high) {
            int middle = low + (high - low) / 2;
            if (comparator.compare(keyOf.apply(sorted.get(middle)), key) <= 0) {
                low = middle + 1;
            } else {
                high = middle;
            }
        }
        return low;
    }

    /** Every element whose key equals {@code key}, in their sorted order. */
    public static <T, K> List<T> binarySearchAll(List<T> sorted, K key, Function<T, K> keyOf,
                                                 Comparator<? super K> comparator) {
        int first = lowerBound(sorted, key, keyOf, comparator);
        int end = upperBound(sorted, key, keyOf, comparator);
        List<T> matches = new ArrayList<>(Math.max(0, end - first));
        for (int i = first; i < end; i++) {
            matches.add(sorted.get(i));
        }
        return matches;
    }

    /**
     * Exact, case-insensitive title search.
     *
     * @param sortedByTitle activities already sorted with {@link #TITLE_ORDER}
     */
    public static List<Activity> binarySearchByTitle(List<Activity> sortedByTitle, String title) {
        return binarySearchAll(sortedByTitle, title.trim(), TITLE_KEY, TITLE_KEY_ORDER);
    }

    /**
     * Exact date search.
     *
     * @param sortedByDate activities already sorted with {@link #DATE_ORDER}
     */
    public static List<Activity> binarySearchByDate(List<Activity> sortedByDate, LocalDate date) {
        return binarySearchAll(sortedByDate, date, DATE_KEY, Comparator.naturalOrder());
    }

    // ================================================================ linear search

    /**
     * Partial, case-insensitive search that visits every record once (O(n)).
     * A blank query matches everything. Dates are matched against their ISO text
     * (yyyy-MM-dd), so "2026-12" finds every activity in December 2026.
     */
    public static List<Activity> linearSearch(List<Activity> activities, String query, PartialField field) {
        return linearSearch(activities, activity -> activity, query, field);
    }

    /**
     * The same linear search for items that contain an activity, such as the Admin Console's
     * records (an activity plus its owner).
     *
     * @param activityOf how to get the activity out of an item
     */
    public static <T> List<T> linearSearch(List<T> items, Function<T, Activity> activityOf, String query,
                                           PartialField field) {
        String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
        List<T> matches = new ArrayList<>();
        for (T item : items) {
            if (needle.isEmpty() || matches(activityOf.apply(item), needle, field)) {
                matches.add(item);
            }
        }
        return matches;
    }

    private static boolean matches(Activity activity, String needle, PartialField field) {
        switch (field) {
            case TITLE:
                return contains(activity.getTitle(), needle);
            case DESCRIPTION:
                return contains(activity.getDescription(), needle);
            case DATE:
                return contains(activity.getDate().toString(), needle);
            case ALL:
            default:
                return contains(activity.getTitle(), needle)
                        || contains(activity.getDescription(), needle)
                        || contains(activity.getDate().toString(), needle);
        }
    }

    private static boolean contains(String text, String lowerCaseNeedle) {
        return text != null && text.toLowerCase(Locale.ROOT).contains(lowerCaseNeedle);
    }
}
