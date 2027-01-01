package momentum.util;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import momentum.model.Activity;

/**
 * Hand-written merge sort and the comparators used to order activities.
 * <p>
 * <b>Why merge sort?</b> It always runs in O(n log n) time (best, average and worst
 * case), and it is <em>stable</em>: records with equal keys keep their relative order,
 * so sorting by priority after sorting by date keeps same-priority records in date order.
 * <p>
 * <b>How it works (divide and conquer):</b>
 * <ol>
 *   <li>Divide: split the range in half at the middle index.</li>
 *   <li>Conquer: sort each half recursively (a range of 0 or 1 element is already sorted).</li>
 *   <li>Combine: merge the two sorted halves by repeatedly taking the smaller front element.</li>
 * </ol>
 * The recursion is log2(n) levels deep and every level merges n elements, giving O(n log n) time.
 * One extra buffer of n elements is used for merging, so the extra space is O(n).
 * <p>
 * The library sorts (Collections.sort, List.sort, Arrays.sort) are deliberately not used.
 */
public final class SortUtil {

    /** Earliest date first. */
    public static final Comparator<Activity> BY_DATE = Comparator.comparing(Activity::getDate);

    /** Shortest duration first. */
    public static final Comparator<Activity> BY_DURATION = Comparator.comparingInt(Activity::getDurationMinutes);

    /** Low, then Medium, then High (enum declaration order). */
    public static final Comparator<Activity> BY_PRIORITY = Comparator.comparing(Activity::getPriority);

    /** Alphabetical by title, ignoring upper/lower case and surrounding spaces. */
    public static final Comparator<Activity> BY_TITLE =
            (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.getTitle().trim(), b.getTitle().trim());

    /** Oldest creation time first (ties broken by id). */
    public static final Comparator<Activity> BY_CREATED =
            Comparator.comparing(Activity::getCreatedAt).thenComparingInt(Activity::getId);

    /** The fields a user can sort the activity table by. */
    public enum SortField {
        DATE("Date", BY_DATE),
        DURATION("Duration", BY_DURATION),
        PRIORITY("Priority", BY_PRIORITY);

        private final String label;
        private final Comparator<Activity> comparator;

        SortField(String label, Comparator<Activity> comparator) {
            this.label = label;
            this.comparator = comparator;
        }

        public Comparator<Activity> getComparator() {
            return comparator;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    private SortUtil() {
    }

    /**
     * Sorts activities by the chosen field.
     *
     * @param ascending true for smallest/earliest first, false for the reverse
     * @return a new sorted list; the input list is not changed
     */
    public static List<Activity> sortActivities(List<Activity> activities, SortField field, boolean ascending) {
        Comparator<Activity> comparator = ascending ? field.getComparator() : field.getComparator().reversed();
        return mergeSort(activities, comparator);
    }

    /**
     * Returns a new list containing the items in the order defined by the comparator.
     * The original list is copied first, so the master collection is never reordered.
     */
    public static <T> List<T> mergeSort(List<? extends T> items, Comparator<? super T> comparator) {
        List<T> result = new ArrayList<>(items);
        if (result.size() < 2) {
            return result;
        }
        List<T> buffer = new ArrayList<>(result); // working space for the merge step
        sortRange(result, buffer, 0, result.size() - 1, comparator);
        return result;
    }

    /** Recursively sorts list[low..high] (both ends inclusive). */
    private static <T> void sortRange(List<T> list, List<T> buffer, int low, int high,
                                      Comparator<? super T> comparator) {
        if (low >= high) {
            return; // 0 or 1 element: already sorted (base case)
        }
        int middle = low + (high - low) / 2; // written this way to avoid int overflow
        sortRange(list, buffer, low, middle, comparator);       // sort left half
        sortRange(list, buffer, middle + 1, high, comparator);  // sort right half
        if (comparator.compare(list.get(middle), list.get(middle + 1)) <= 0) {
            return; // halves are already in order: skip the merge (fast on sorted input)
        }
        merge(list, buffer, low, middle, high, comparator);
    }

    /** Merges the sorted runs list[low..middle] and list[middle+1..high]. */
    private static <T> void merge(List<T> list, List<T> buffer, int low, int middle, int high,
                                  Comparator<? super T> comparator) {
        for (int i = low; i <= high; i++) {
            buffer.set(i, list.get(i));
        }
        int left = low;          // next unused element of the left run
        int right = middle + 1;  // next unused element of the right run
        int target = low;        // next position to fill in the list
        while (left <= middle && right <= high) {
            // "<=" takes from the left run on ties, which keeps the sort stable
            if (comparator.compare(buffer.get(left), buffer.get(right)) <= 0) {
                list.set(target++, buffer.get(left++));
            } else {
                list.set(target++, buffer.get(right++));
            }
        }
        while (left <= middle) {   // copy whatever is left of the left run
            list.set(target++, buffer.get(left++));
        }
        while (right <= high) {    // copy whatever is left of the right run
            list.set(target++, buffer.get(right++));
        }
    }
}
