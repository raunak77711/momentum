# Data structures and algorithms

Every structure and algorithm the coursework asks for has a real job in Momentum. This page
explains where each one is, why it was chosen, and what its operations cost.

- *n* is the number of records.
- Measured times are in [testing/performance-results.md](testing/performance-results.md).
- Tests use the IDs from [testing/automated-test-results.md](testing/automated-test-results.md)
  (TC-...), [testing/ui-walkthrough-results.md](testing/ui-walkthrough-results.md) (UI-...) and
  [testing/admin-ui-walkthrough-results.md](testing/admin-ui-walkthrough-results.md) (AUI-...).

## Summary

| Structure / algorithm | Where | Job in Momentum | Demonstrated by |
|---|---|---|---|
| `ArrayList<Activity>` | `Workspace.activities` | Master list of a user's activities | TC-DS-01, TC-ACT-01 to 05, UI-04 to UI-10 |
| `LinkedList<Milestone>` | `Goal.milestones` | Ordered steps of a goal | TC-GOAL-02 to 06, UI-16 |
| `Queue<Activity>` (`ArrayDeque`) | `RecentActivityQueue.queue` | The five most recently added activities (Home carousel, Dashboard table) | TC-QUE-01 to 04, TC-ACT-06, UI-10, UI-24 |
| `Stack<UndoAction>` | `Workspace.undoStack` | Multi-level undo of create, update and delete | TC-DS-03, TC-ACT-03 to 07, UI-09, UI-10 |
| `HashSet<String>` | `Workspace.categoryNames` | Instant duplicate check of normalised category names | TC-DS-02, TC-CAT-01 to 05, UI-15 |
| Merge sort | `SortUtil.mergeSort` | Sorting by date, duration, priority (and by title or date before a binary search) | TC-SORT-01 to 11, UI-14 |
| Binary search | `SearchUtil.binarySearchByTitle/ByDate` | Exact search by title or date, returning every match | TC-SRCH-01 to 08, TC-ACT-09, UI-12 |
| Linear search | `SearchUtil.linearSearch` | Partial search in title, description or date | TC-SRCH-09 to 13, TC-ACT-11, UI-13 |

**In the Admin Console** the same structures and algorithms work on the data of all accounts:

| Structure / algorithm | Where | Job | Demonstrated by |
|---|---|---|---|
| `ArrayList` | `AccountRegistry.users`, `AuditLog.entries`, `AdminData.getAllRecords` | Accounts, audit entries, and the records of all accounts | TC-USR-01, TC-AUD-01, AUI-03 |
| `HashMap<String, Workspace>` | `AdminData.workspaces` | Finds one account's data by username in O(1) | TC-REC-01 |
| `HashMap<String, CategoryStat>` | `AdminDashboardController.getStats` | Adds up equal category names of different accounts | TC-OVR-02 |
| `HashSet<String>` | `AccountRegistry.namesInUse` | Duplicate usernames, O(1) | TC-SEC-05 |
| `Queue` (`ArrayDeque`) | `AdminDashboardController.recentRecords` | The five latest records of all accounts | TC-OVR-03 |
| `Stack<String>` | `AdminData.changedOwners` | Whose record changed last, so Undo reverses the latest change in the right account | TC-REC-03 |
| Merge sort, binary and linear search | `SearchPipeline.run`, `UserManagementController.findAccounts` | Records of all accounts; accounts by any column | TC-REC-08 to 10, TC-USR-02, AUI-08, AUI-09, AUI-11 |

`SearchPipeline.run` is generic. It gets a function that takes the activity out of an item, so
one implementation serves both the user's activities and the console's records with an owner.

## ArrayList: the master activity list

**Why.** Activities are displayed as a numbered table, appended far more often than inserted
in the middle, and read by position during sorting and searching. `ArrayList` gives O(1)
access by index and amortised O(1) appends, and it keeps insertion order, which is the "as
created" order of the records.

| Operation in Momentum | Method | Cost |
|---|---|---|
| Add a new record at the end | `Workspace.addActivity` → `activities.add(a)` | O(1) amortised |
| Retrieve by id | `Workspace.findActivity` (linear scan for the id) | O(n) |
| Modify | `Activity.copyDetailsFrom` on the found object | O(1) after finding |
| Remove | `Workspace.removeActivity` → `activities.remove(index)` | O(n) (later elements shift) |
| Re-insert at the old position (undo of delete) | `Workspace.insertActivity(index, a)` | O(n) |
| Traverse | `for (Activity a : activities)` in statistics, filters and linear search | O(n) |

A `HashMap<Integer, Activity>` would make lookup by id O(1). For a personal list of hundreds
or a few thousand records, the scan takes microseconds, and one list keeps the code simple.

## LinkedList: ordered milestones

**Why.** A goal's milestones are an ordered chain of steps. The operations users perform on
them are ordered: insert a step after another, remove a step, move a step up or down, and walk
through the steps to count the completed ones. A `LinkedList` represents exactly that. The
order is the structure itself, so milestones need no "position" field that could get out of
step.

```java
public void moveMilestone(int fromIndex, int toIndex) {   // Goal.java
    if (fromIndex == toIndex) {
        return;
    }
    Milestone moving = milestones.remove(fromIndex);       // unlink the node
    milestones.add(toIndex, moving);                       // link it in at the new position
}
```

| Operation | Method | Cost |
|---|---|---|
| Add at the end | `addMilestone` → `addLast` | O(1) |
| Insert after the selected step | `insertMilestone(index, m)` → `add(index, m)` | O(n) to walk to the position, O(1) to link |
| Remove | `removeMilestone(index)` | O(n) walk, O(1) unlink |
| Rearrange (move up/down) | `moveMilestone(from, to)` | O(n) |
| Traverse for progress | `countCompletedMilestones()` | O(n) |

Progress is `round(completed × 100 / total)`. A goal with zero milestones is defined as 0%
and not completed, which avoids dividing by zero (TC-GOAL-01).

**Trade-off.** Index-based access on a linked list must walk the nodes. Goals have a handful of
milestones, so this costs nothing measurable. For long lists with frequent `get(i)`, an
`ArrayList` would be faster.

## Queue: the five most recently added activities

**Why.** "Recently added" is first-in-first-out by nature: each new activity joins at the
back, and once there are more than five, the oldest leaves from the front. `ArrayDeque` is
the standard `Queue` implementation, with O(1) `offer` and `poll`.

```java
public void add(Activity activity) {          // RecentActivityQueue.java
    queue.offer(activity);                    // join at the tail
    while (queue.size() > CAPACITY) {         // CAPACITY = 5
        queue.poll();                         // the oldest leaves from the head
    }
}
```

The queue is kept consistent with the master list:

- **Edits.** The queue holds references to the same `Activity` objects, so an edited title
  shows up at once.
- **Deletes.** `Workspace.removeActivity` removes the record from the queue and calls
  `rebuild`, so the next-newest record moves back in and the queue still shows five.
- **Undo.** Undoing a create or delete calls `rebuild` too (TC-ACT-06, UI-10).
- **Restart.** The queue's order is saved in `recent.csv` and restored at sign-in (TC-FILE-01,
  UI-23). A missing or damaged file is rebuilt from the creation times.

| Operation | Cost |
|---|---|
| `add` (offer + at most one poll) | O(1) |
| `remove(activity)` | O(5), so O(1) |
| `rebuild(all)` (five passes to find the newest records) | O(5n), so O(n) |
| `newestFirst()` for display | O(5) |

## Stack: undo

**Why.** Undo must reverse the *most recent* change first: last-in-first-out. Every create,
update or delete pushes an `UndoAction`, and Undo pops it.

An `UndoAction` stores exactly what is needed to reverse its change:

| Type | Stored | Undo does |
|---|---|---|
| CREATE | the new record | removes it |
| UPDATE | a copy of the record *before* the edit | copies the old values back into the same object (same id) |
| DELETE | the deleted record and its index in the list | inserts it again at the same index (same id and position) |

Each action also stores the category's name. If that category was deleted in the meantime,
undo re-creates it, so the restored record never points at a missing category (TC-ACT-07).
Repeated undo walks back through the history: DELETE, then UPDATE, then CREATE (TC-ACT-05,
UI-10). An edit that changes nothing pushes no action (TC-ACT-12). If saving fails, the
in-memory change is reversed and the action is pushed back, so memory and disk stay the same.

| Operation | Cost |
|---|---|
| `push`, `pop`, `peek` | O(1) |
| Reversing a CREATE or DELETE | O(n) because of the ArrayList removal or insertion |

The undo history lasts for one session. It is not saved, so it starts empty after signing in
again.

`java.util.Stack` is a legacy class (it extends the synchronised `Vector`). Today
`ArrayDeque` used as a stack is usually recommended. `Stack` is used here because the
coursework names it, and its `push`, `pop` and `peek` make the LIFO behaviour obvious.

## HashSet: duplicate category names

**Why.** Before a category is created or renamed, Momentum must know whether the name is
already taken. A `HashSet` answers `contains` in O(1) on average, whatever the number of
categories. Names are normalised first, so the check ignores case and extra spaces:

```java
public static String normalize(String name) {          // Category.java
    return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
}
// "  Creative   Work " and "creative work" both become "creative work"
```

The set is kept in step on every change: `addCategory` adds the normalised name,
`renameCategory` removes the old one and adds the new one, and `removeCategory` removes it
(TC-DS-02). Renaming a category to a different letter case of its own name is allowed
(TC-CAT-03).

## Merge sort

**Where.** `SortUtil.mergeSort(List<? extends T>, Comparator<? super T>)`, which is generic
and comparator-based. `SortUtil.sortActivities(list, field, ascending)` picks the comparator
(`BY_DATE`, `BY_DURATION` or `BY_PRIORITY`) and reverses it for descending order.
`Collections.sort`, `List.sort` and `Arrays.sort` are not used anywhere in `src/`.

**Why merge sort.**
- It is always O(n log n): best, average and worst case.
- It is **stable**: records with equal keys keep their relative order. With 10,000 records
  there are many equal dates and durations, and a stable sort gives a predictable table.
- Quicksort has an O(n²) worst case and is not stable. Insertion sort is O(n²).

**Divide and conquer.**

1. **Divide.** Split the range `low..high` at `middle`.
2. **Conquer.** Sort each half recursively. A range of 0 or 1 element is already sorted (the
   base case).
3. **Combine.** Merge the two sorted halves into one sorted run.

```java
private static <T> void sortRange(List<T> list, List<T> buffer, int low, int high,
                                  Comparator<? super T> comparator) {
    if (low >= high) {
        return;                                            // 0 or 1 element: sorted
    }
    int middle = low + (high - low) / 2;                   // avoids int overflow
    sortRange(list, buffer, low, middle, comparator);      // sort left half
    sortRange(list, buffer, middle + 1, high, comparator); // sort right half
    if (comparator.compare(list.get(middle), list.get(middle + 1)) <= 0) {
        return;                                            // already in order: skip merge
    }
    merge(list, buffer, low, middle, high, comparator);
}
```

**The merge procedure.**
1. Copy `low..high` into the buffer.
2. Keep three positions: `left` (next element of the left run), `right` (next element of the
   right run) and `target` (next position to fill).
3. Repeatedly take the smaller front element. On a tie, take from the left run (`<= 0`).
   This is what makes the sort stable.
4. When one run is used up, copy the rest of the other.

**Complexity.**
- **Time: O(n log n).** The recursion has log₂ n levels, and each level merges n elements in
  total. Measured: 126,509 comparisons for 10,000 records against n log₂ n = 132,877.
- **Best case.** Thanks to the "already in order" check, sorting data that is already sorted
  needs only about n comparisons.
- **Space: O(n).** One buffer of n references is allocated once and reused by every merge,
  plus O(log n) for the recursion stack.
- The input list is copied first, so the master list is never reordered (TC-SORT-09).

**Tested.** Empty list, one element, duplicates (stability), already sorted, reverse sorted,
5,000 random values against a reference sort used only as a test oracle, every field in both
directions (TC-SORT-01 to 11, UI-14).

## Binary search (exact match)

**Where.** `SearchUtil.binarySearchAll`, built on `lowerBound` and `upperBound`.
`binarySearchByTitle` and `binarySearchByDate` call it for a plain list of activities (used by
the tests and the benchmark). A classic single-result `binarySearch` is also provided and tested.

**Idea.** In a sorted list, compare the key with the middle element. If the middle is smaller,
the key can only be in the right half; otherwise it is in the left half. Each step halves the
range, so at most about log₂ n steps are needed.

**Returning every match.** Several activities can share a title ("Morning run") or a date. A
plain binary search stops at *one* of them. Momentum therefore runs two searches:
- `lowerBound` finds the first position whose key is **≥** the search key;
- `upperBound` finds the first position whose key is **>** the search key;
- every element in between is a match.

```java
public static <T, K> int lowerBound(List<T> sorted, K key, Function<T, K> keyOf,
                                    Comparator<? super K> comparator) {
    int low = 0;
    int high = sorted.size();                  // search the half-open range [low, high)
    while (low < high) {
        int middle = low + (high - low) / 2;
        if (comparator.compare(keyOf.apply(sorted.get(middle)), key) < 0) {
            low = middle + 1;                  // middle is too small: go right
        } else {
            high = middle;                     // middle could be the first match: go left
        }
    }
    return low;
}
```

**The same comparator for sorting and searching.** Binary search only works if the list is
sorted by exactly the order the search uses. Titles are compared case-insensitively after
trimming (`SearchUtil.TITLE_ORDER` / `TITLE_KEY_ORDER`). The same objects are passed to
`mergeSort` and to the search, so "MORNING RUN" finds "Morning run" and "morning run"
(TC-SRCH-02, TC-ACT-09, UI-12).

**Preprocessing versus search.** `ActivityController.query` first applies the filters.
`SearchPipeline.run` then merge-sorts a *copy* of the filtered records by the search key
(preprocessing, O(n log n)) and searches it with `binarySearchAll` (O(log n + k) for k matches).
It times both steps separately, and the line above the table shows them as "Binary search for
title: merge sort … ms + search … ms". The list is re-sorted for every search because records
may have changed since the last one.

| | Cost |
|---|---|
| Preprocessing (merge sort by key) | O(n log n) time, O(n) space |
| Search | O(log n + k): two binary searches plus copying the k matches |
| Measured comparisons per search, 10,000 records | 26.8, against 2 × log₂ n = 26.6 |

## Linear search (partial match)

**Where.** `SearchUtil.linearSearch(list, query, field)` with `PartialField` TITLE,
DESCRIPTION, DATE or ALL.

**Idea.** Look at every record once and keep those whose chosen field contains the query text,
ignoring case. Partial matches ("run" inside "Morning run", "2026-12" inside a date) cannot use
binary search, because the matching records are not next to each other in any sort order. So
a linear scan is the right tool, and it needs no preprocessing.

```java
public static <T> List<T> linearSearch(List<T> items, Function<T, Activity> activityOf, String query,
                                       PartialField field) {
    String needle = query == null ? "" : query.trim().toLowerCase(Locale.ROOT);
    List<T> matches = new ArrayList<>();
    for (T item : items) {                                 // every record, in list order
        if (needle.isEmpty() || matches(activityOf.apply(item), needle, field)) {
            matches.add(item);
        }
    }
    return matches;
}
```

`activityOf` gets the activity out of an item. For a plain list of activities it returns the
item itself.

| | Cost |
|---|---|
| Time | O(n × m): n records, each checked with `contains` over a field of up to m characters |
| Space | O(k) for the k matches |
| Preprocessing | none |

## Choosing between them

- One exact lookup on unsorted data: sorting first (O(n log n)) costs more than a linear scan
  (O(n)). The benchmark's section 4 shows this.
- Binary search pays off when the same sorted list is searched many times, or when the data
  is kept sorted.
- Momentum uses binary search for exact title and date lookups as the coursework requires,
  reports the sorting cost honestly next to the search time, and uses linear search wherever
  partial matching is needed.
