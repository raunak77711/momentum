package momentum.model;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.List;
import java.util.Queue;

/**
 * The five most recently added activities, kept in a first-in-first-out {@link Queue}.
 * <p>
 * New activities join at the tail. When a sixth one arrives, the oldest entry is
 * removed from the head, so the queue never holds more than {@link #CAPACITY} items.
 * ArrayDeque is used as the Queue implementation: offer() and poll() are O(1).
 */
public class RecentActivityQueue {

    public static final int CAPACITY = 5;

    private final Queue<Activity> queue = new ArrayDeque<>();

    /** Adds a newly created activity; evicts the oldest entry when capacity is exceeded. */
    public void add(Activity activity) {
        queue.offer(activity);
        while (queue.size() > CAPACITY) {
            queue.poll();
        }
    }

    /** Removes an activity (matched by id) if it is in the queue. */
    public boolean remove(Activity activity) {
        return queue.remove(activity);
    }

    public boolean contains(Activity activity) {
        return queue.contains(activity);
    }

    public int size() {
        return queue.size();
    }

    public void clear() {
        queue.clear();
    }

    /**
     * Restores a saved queue (oldest first), for example after restarting the app.
     * Going through {@link #add} keeps the capacity rule in force.
     */
    public void restore(List<Activity> oldestFirst) {
        queue.clear();
        for (Activity activity : oldestFirst) {
            add(activity);
        }
    }

    /**
     * Rebuilds the queue from the full activity list after a deletion or an undo, so it
     * again holds the five newest records that still exist. Five passes over the list pick
     * the newest, second newest, and so on: O(5n), with no full sort needed.
     */
    public void rebuild(List<Activity> allActivities) {
        List<Activity> newestFirst = new ArrayList<>();
        for (int round = 0; round < CAPACITY; round++) {
            Activity newest = null;
            for (Activity candidate : allActivities) {
                if (!newestFirst.contains(candidate) && (newest == null || isNewer(candidate, newest))) {
                    newest = candidate;
                }
            }
            if (newest == null) {
                break;
            }
            newestFirst.add(newest);
        }
        queue.clear();
        for (int i = newestFirst.size() - 1; i >= 0; i--) {
            queue.offer(newestFirst.get(i));
        }
    }

    /** Entries from the head (oldest) to the tail (newest): the order they are saved in. */
    public List<Activity> oldestFirst() {
        return new ArrayList<>(queue);
    }

    /** Entries newest first: the order the dashboard and home screen show them in. */
    public List<Activity> newestFirst() {
        List<Activity> result = new ArrayList<>(queue.size());
        for (Activity activity : queue) {
            result.add(0, activity);
        }
        return result;
    }

    private static boolean isNewer(Activity a, Activity b) {
        int byTime = a.getCreatedAt().compareTo(b.getCreatedAt());
        return byTime > 0 || (byTime == 0 && a.getId() > b.getId());
    }
}
