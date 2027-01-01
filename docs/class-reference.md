# Java classes and methods

This page supports report section 4. For each important class it gives the purpose, the key
attributes and why they matter, and how the main methods work, with snippets of the most
important methods. Every class also has Javadoc comments in the source. The class diagram is
in [diagrams/class-diagram.md](diagrams/class-diagram.md). Snippets of the algorithms
(`mergeSort`, `lowerBound`, `linearSearch`) and data structures are in
[data-structures-and-algorithms.md](data-structures-and-algorithms.md).

**Size:** 129 Java source files in `src/` (18,265 lines by `wc -l`, including comments and blank lines) and
33 Java files in `test/` (unit tests plus the report, benchmark, screenshot and walkthrough tools).

---

## Model (`momentum.model`)

### Activity
**Purpose:** one activity record, the main entity of the CRUD operations.

| Attribute | Why it matters |
|---|---|
| `final int id` | Unique and never reused (taken from `Workspace.takeNextActivityId`). Undo restores records under the same id, and `equals` compares ids. |
| `title`, `description` | Searched by binary search (title) and linear search (title, description). |
| `int categoryId` | Refers to a `Category` by id, not by name, so renaming a category never breaks the link. |
| `LocalDate date`, `int durationMinutes` | Sort keys, and the inputs of every time statistic. |
| `Priority priority`, `ActivityStatus status` | Enums: only valid values can exist. Priority's declaration order LOW < MEDIUM < HIGH is its sort order. |
| `int goalId` | Optional link to a goal (`NO_GOAL = 0`). |
| `final LocalDateTime createdAt` | Orders the recent-activity queue. |
| `boolean sample` | Marks demonstration records, so they can be labelled and removed. |

**Methods:**
- `copy()` makes an independent snapshot, which undo stores.
- `copyDetailsFrom(other)` updates the editable fields in place, keeping id and creation time.
- `isCompleted()`, `hasGoal()`: small helpers.

### Category
**Purpose:** a user-defined activity category.
- **Attributes:** `final int id` and `String name`.
- **`normalize(name)`** (static) trims the name, collapses inner spaces and lowercases it. The
  result is the key used in the duplicate-check `HashSet`.

### Goal and Milestone
**Purpose:** a personal goal and its ordered steps.

`Goal` has `id`, `title`, `description`, `targetDate`, `createdAt`, `sample`, and
**`LinkedList<Milestone> milestones`**, whose order is the order of the steps. Methods:
- `addMilestone`, `insertMilestone(index, m)`, `removeMilestone(index)` and
  `moveMilestone(from, to)` change the list (LinkedList insert, remove and relink).
- `getProgressPercent()` traverses the list, counts completed milestones and returns
  `round(done × 100 / total)`, or 0 for a goal without milestones.
- `getMilestones()` returns an unmodifiable view, so only `Goal`'s own methods can change the
  order.

`Milestone` has `id`, `title` and `completed`. It has no position field: its position is its
place in the list.

### User
**Purpose:** a local account. It is immutable: `withActive(...)` returns a changed copy, so an
account that is being shown cannot be altered by accident.
- **Attributes:** `id` (never reused), `username`, `displayName`, `salt`, `passwordHash`,
  `iterations`, `createdAt`, `Role role`, `boolean active`.
- There is a `withId` and a `withActive`, but no method that changes the role.
- The password itself is never stored. Storing `iterations` per account allows the hashing
  strength to be raised later without locking older accounts out.

### Role
**Purpose:** what an account is allowed to do: `USER` or `ADMIN`. `fromText` reads the value
stored in `users.csv` and throws `IllegalArgumentException` for anything else. `FileHandler`
then treats the account as a `USER`.

### AuditEntry
**Purpose:** one line of the audit log: `timestamp`, `administrator`, `Action action`, `target`,
`Outcome outcome` (`SUCCESS`, `DENIED`, `FAILED`). The static methods `account(...)`,
`activity(owner, id)` and `category(owner, id)` build the target text, for example
`activity:sam/11`, so it is written the same way everywhere.

### UndoAction
**Purpose:** one reversible change, kept on the undo `Stack`.
- **Attributes:** `Type type` (CREATE, UPDATE, DELETE), `Activity snapshot`, `int index` (the
  list position of a deleted record), `String categoryName` (so a deleted category can be
  re-created).
- **Methods:** `forCreate`, `forUpdate` and `forDelete` are factory methods, so each type
  stores exactly what its undo needs. `describe()` gives the text of the Undo tooltip.

### RecentActivityQueue
**Purpose:** the five most recently added activities, first in, first out.
- **Attributes:** `CAPACITY = 5` and `Queue<Activity> queue = new ArrayDeque<>()`.
- **Methods:**
  - `add` offers the activity, then polls while the size is above 5.
  - `remove(activity)`.
  - `rebuild(all)` picks the five newest records by creation time (used after deletes, undo
    and damaged files).
  - `restore(saved)` loads the saved order at sign-in.
  - `newestFirst()` gives the display order.

### Workspace
**Purpose:** all data of the signed-in user in memory: the **single authoritative state**.

| Attribute | Structure | Why |
|---|---|---|
| `activities` | `ArrayList<Activity>` | master list: indexed, ordered, cheap appends |
| `categories` / `categoryNames` | `ArrayList<Category>` / `HashSet<String>` | list for display; set for O(1) duplicate checks |
| `goals` | `ArrayList<Goal>` | small ordered list |
| `recentActivities` | `RecentActivityQueue` | FIFO of five |
| `undoStack` | `Stack<UndoAction>` | LIFO undo history |
| `listeners` | `List<DataChangeListener>` | screens to notify after a change |
| `next...Id` counters | `int` | IDs keep increasing and are never reused |

**Methods:**
- `addActivity` appends to the list and the queue. `insertActivity(index, a)` puts a record
  back at its old position.
- `removeActivity(id)` removes it from the list and, if needed, rebuilds the queue.
- `addCategory`, `renameCategory` and `removeCategory` keep the `HashSet` in step.
- `pushUndo` and `popUndo` use the stack.
- `fireDataChanged()` notifies the listeners.

### Enums and the listener: Priority, ActivityStatus, DataChangeListener
`Priority` (LOW, MEDIUM, HIGH) and `ActivityStatus` (PLANNED, IN_PROGRESS, COMPLETED) each
hold their display label. `DataChangeListener` is a one-method interface (`onDataChanged`);
`NavigationController` registers one that refreshes the visible page after a change.

### Records: DashboardStats, HomeSummary, ChartPoint, CategoryStat, GoalProgress, ActivityHeatmap, HeatmapDay
Immutable Java `record`s that carry results calculated by `DashboardController` to the
screens. They are built fresh on every refresh, never stored, so they cannot go out of date.
- `HeatmapDay`: one day of the heatmap (date, completed count, completed minutes, shade level 0–4).
- `ActivityHeatmap`: the list of days from `firstDay` (a Monday) to `today`, the period's
  totals and streaks, and the shade rule. `WEEKS = 53`, `LEVELS = 4`;
  `levelFor(count, scale)` = `ceil(count × 4 / scale)` (0 for no completions), where
  `scaleFor(busiest)` is the busiest day's count but at least 4; `lowestCount(level)` and
  `highestCount(level)` give the range of counts a shade stands for (used by the legend).

Three more carry data to the Admin Console:
- `ActivityRecord`: an activity with its owner and category name. Activity numbers are only
  unique within one account, so owner and number together identify a record.
- `AccountSummary`: an account without its salt and hash, plus its record counts. The user
  management page only ever receives this class, so it cannot show a hash.
- `AdminStats`: every figure of the console's Overview.

---

## Controllers (`momentum.controller`)

### ActivityController
**Purpose:** all activity business logic: create, update, delete, quick status change, undo,
and filtering before the shared search and sort steps (`SearchPipeline`).
- **Attributes:** the `Workspace` (state), the `FileHandler` (saving) and a `Clock` (today's
  date; a fixed clock makes tests repeatable).

**`createActivity`** validates first, then changes the model, then commits:

```java
public Activity createActivity(ActivityForm form) throws IOException {
    beforeChange();                                            // empty here; see AdminActivityController
    Activity values = validate(form, 0, null, false);          // throws ValidationException
    Activity created = new Activity(workspace.takeNextActivityId(), values.getTitle(),
            values.getDescription(), values.getCategoryId(), values.getDate(),
            values.getDurationMinutes(), values.getPriority(), values.getStatus(),
            values.getGoalId(), now(), false);
    workspace.addActivity(created);                            // ArrayList + Queue
    commit(UndoAction.forCreate(created, getCategoryName(created.getCategoryId())));
    return created;
}

/** Saves the change; on success records it for undo, otherwise reverses it. */
private void commit(UndoAction action) throws IOException {
    try {
        fileHandler.saveActivities(workspace);
    } catch (IOException e) {
        revert(action);              // memory goes back to what is on disk
        afterChange(action, false, false);
        throw e;                     // the view shows a friendly message
    }
    workspace.pushUndo(action);      // Stack
    afterChange(action, false, true);
    workspace.fireDataChanged();     // every screen refreshes
}
```

**Other methods:**
- `updateActivity` keeps a `copy()` of the old state, then `copyDetailsFrom` the new values.
  If nothing changed, it saves nothing and records no undo step.
- `deleteActivity` remembers the index for undo.
- `undo()` pops the stack and reverses the action: CREATE removes the record, UPDATE copies
  the old values back, DELETE re-inserts the record at its index. It re-creates a deleted
  category if needed, then saves. If saving fails, it puts everything back.
- `query(ActivityQuery)`:
  1. Filters by category and status in a linear pass, then calls `SearchPipeline.run`.
  2. If there is search text, either merge-sorts by the key and runs a binary search (exact),
     or runs a linear search (partial), timing each step.
  3. Merge-sorts the result by the chosen field and direction.
  4. Returns a `QueryResult` with the rows, the counts, the algorithm name and the times.
- `validate` (private) calls `Validator` for every field and checks that the category and
  goal exist.

### CategoryController
**Purpose:** create, rename and delete categories, and report their usage.
- `addCategory(name)` cleans the name with `Validator.validateCategoryName`, rejects it if
  `workspace.isCategoryNameTaken` (the HashSet), then adds and saves it.
- `renameCategory` skips the duplicate check when only the letter case or spacing changes
  (so "fitness" can become "Fitness"); any other new name must not already be taken.
- `deleteCategory` refuses while activities use the category ("used by N activities").
- `moveActivitiesAndDelete(from, to)` moves those activities to another category first.
- `getCategoryUsage()` counts the activities and completed minutes of each category.

### GoalController
**Purpose:** goals and milestones.
- `createGoal`, `updateGoal` and `deleteGoal`. Deleting a goal keeps its activities and
  removes their link to it.
- `addMilestone(goalId, title, position)`, `renameMilestone`, `removeMilestone`,
  `moveMilestone(goalId, milestoneId, ±1)` and `setMilestoneCompleted`.
- Each method validates, changes the goal, saves `goals.csv` and `milestones.csv`, and rolls
  back if the save fails.

### DashboardController
**Purpose:** every figure on the Dashboard and Home screen, recalculated from the stored
records on each request.
- `getDashboardStats()` makes one pass over the activities and counts:
  - total, completed and pending (Planned + In Progress) activities;
  - High, Medium and Low priority activities (any status), for the priority donut;
  - completed minutes in total, this ISO week (Monday to Sunday) and this calendar month;
  - completed minutes per day, used for the 7-day, 8-week and 6-month chart series.
  It then adds the category distribution (most records first), the categories that have
  completed time (most minutes first, for the time-by-category donut; both lists are ordered
  with `SortUtil.mergeSort`, ties alphabetical), the goal progress and the recent queue. The
  completion rate is `completed × 100 / total`, defined as 0 when there are no records, so
  there is never a division by zero.
- `getHomeSummary()` returns today's activities, today's completion percentage, this week's
  productive time, active goals and the recent queue.
- `greeting()` returns "Good morning" before 12:00, "Good afternoon" before 17:00 and
  "Good evening" after that.
- `getActivityHeatmap()` covers this week and the 52 weeks before it (366–371 days, ending
  today). One pass over the activities groups the *completed* ones dated in that period into a
  `HashMap<LocalDate, int[]>` (count and minutes per day). One pass over the days, oldest first,
  then builds a `HeatmapDay` for each, counts the active days and finds the longest run of
  active days in a row.
- `currentStreak(days)` (package-private, static) counts active days backwards from today,
  skipping an empty today, because a streak that reached yesterday is still current until
  today ends.

### AuthController
**Purpose:** registration, both sign-ins, sign-out and the set-up of the first administrator.
- `register(name, username, password, confirmation)` validates every field in form order,
  rejects a username that is already taken (case-insensitive), creates a salt and a PBKDF2
  hash, and saves `users.csv`. It always creates a `USER`: there is no parameter for the role.
- `login(username, password)` signs in ordinary users. A wrong password and an unknown user get
  the same message after the same amount of hashing, so it does not reveal which usernames exist.
- `loginAdmin(username, password)` needs a correct password **and** the role `ADMIN`, and logs
  every attempt:

```java
User user = checkPassword(username, password, "Incorrect administrator username or password.");
if (!user.isAdmin()) {
    throw new ValidationException(Validator.FIELD_PASSWORD,
            "This account does not have administrator access. Go back to the user login.");
}
session.begin(user);
```

- `beginAdminSetup()` writes the one-time code; `setUpAdministrator(...)` checks it and creates
  the first administrator (see [roles-and-administration.md](roles-and-administration.md)).
- `logout()` ends the `Session`.
- `openWorkspace(user)` loads the user's files into a `Workspace`, and seeds the sample
  records once for a new account.

### NavigationController
**Purpose:** the application flow.
- `start()` shows the sign-in screen.
- `signIn(user)` (private, called after a successful sign-in) opens the workspace, creates the
  controllers and screens, and registers a `DataChangeListener` that refreshes the visible page.
- `openAdminConsole(administrator)` (private) hands over to an `AdminNavigationController`.
- The constructor calls `fileHandler.setAccessPolicy(...)`, so every later access to an
  account's records is checked.
- `navigate(page)` shows a page and calls its `refresh()`.
- `openGoal(goalId)` and `openCompletedOn(date)` open the Goals page on one goal, or the
  Activities page on one day's completed activities (from the Dashboard heatmap).
- `logout()` ends the session and forgets every controller and screen of either workspace.
- Also: `setDarkTheme(dark)` and the keyboard shortcuts.

### SettingsController
**Purpose:** app-wide preferences (theme, last username) in `settings.properties`.

### Plain carriers: ActivityForm, ActivityQuery, RecordQuery, QueryResult
Records that carry the form's raw text to the controller, the table's filter, search and sort
choices, and the query results. `RecordQuery` adds the owner, the category name and a date
period for the Admin Console. `QueryResult<T>` is generic, because its rows are activities in
one workspace and activity records in the other.

### SearchPipeline
**Purpose:** the search and sort steps both workspaces share. `run(filtered, activityOf, query,
total)` takes items of any type and a function that gets the activity out of an item. It
merge-sorts a copy and runs the binary search (exact), or runs the linear search (partial),
times each step, and merge-sorts the matches for display.

---

## Roles and administration (`momentum.controller`)

[roles-and-administration.md](roles-and-administration.md) explains how these work together.

### Session, AuthorizationService, AccessPolicy
- `Session` holds the signed-in account. `begin` and `end` are package-private, so only
  `AuthController` uses them and no screen can sign somebody in.
- `AuthorizationService` answers what that account may do. `requireAdmin()` returns the
  administrator or throws an `AuthorizationException`; `checkUserData(username)` lets users reach
  only their own records. Both look the account up in the account list, not in the copy made at
  sign-in:

```java
private User currentUser() {
    User signedIn = session.getUser();
    User stored = signedIn == null ? null : accounts.findLoaded(signedIn.getUsername());
    return stored != null && stored.getId() == signedIn.getId() && stored.isActive() ? stored : null;
}
```

- `AccessPolicy` (in `momentum.util`) is the interface through which `FileHandler` asks the same
  questions before it opens an account's records.

### AccountRegistry
**Purpose:** all accounts in memory, and the rules nobody may break.
- **Attributes:** `ArrayList<User> users` (registration order) and `HashSet<String> namesInUse`
  (O(1) duplicate check).
- `addUser` accepts only `USER`; `addAdministrator` works only while there is no active
  administrator; `setActive` and `remove` refuse to touch the last active administrator.
- Every change is saved first and only then used in memory. `load()` also upgrades an old
  `users.csv`.

### AdminOperations and AuditLog
**Purpose:** the frame around every administrative change, in one place so that no operation
can forget a step:

```java
void run(Action action, String target, Operation operation) throws IOException {
    User admin = authorization.requireAdmin();                              // 1. permission
    try {
        operation.run();                                                    // 2. the work
    } catch (AuthorizationException e) {
        auditLog.record(admin.getUsername(), action, target, Outcome.DENIED);
        throw e;
    } catch (IOException e) {
        auditLog.record(admin.getUsername(), action, target, Outcome.FAILED);
        throw e;
    }
    auditLog.record(admin.getUsername(), action, target, Outcome.SUCCESS);  // 3. the audit entry
}
```

`AuditLog` keeps the entries in an `ArrayList` and saves them to `audit-log.csv` after each one.

### AdminData, AdminActivityController, AdminCategoryController
- `AdminData` loads one `Workspace` per ordinary account into a `HashMap`, and creates one record
  and one category controller for each. `getAllRecords()` returns every record with its owner. A
  `Stack<String>` of usernames remembers whose record changed last, for Undo.
- The two controllers extend the user's `ActivityController` and `CategoryController`. They
  override `beforeChange()` (permission) and `afterChange(...)` (audit entry). The activity
  controller also overrides `getOwnerLabel()`, so the form can name the owner.

### UserManagementController
- `findAccounts(text, sort, ascending)` searches by number, username or name (linear search) and
  sorts with `SortUtil.mergeSort`.
- `setActive(username, active)` and `deleteAccount(username, confirmation)` work on ordinary
  accounts only. Deleting needs the username typed, sets the folder aside first, and puts it
  back if the account cannot be removed.

### RecordManagementController, AdminDashboardController
- `query(RecordQuery)` filters the records of all accounts by owner, category, status and
  period, then calls `SearchPipeline.run`.
- `getStats()` adds up each account's `DashboardController` figures. A `HashMap` joins equal
  category names, and a `Queue` of five keeps the most recent records.

### AuditController, BackupController, AdminNavigationController
- `AuditController.find(text, action, outcome)` returns matching entries, newest first.
- `BackupController.createBackup()` has `FileHandler` write and check a zip of the data folder.
- `AdminNavigationController` builds the console's six pages, shortcuts and page changes.

---

## Utilities (`momentum.util`)

### SortUtil and SearchUtil
These hold the hand-written algorithms (merge sort; binary search with lower and upper bound;
linear search) and their comparators. See
[data-structures-and-algorithms.md](data-structures-and-algorithms.md).

### Validator and ValidationException
**Purpose:** all input rules in one place.
- Each method returns a clean value or throws a `ValidationException` (a subclass of
  `IllegalArgumentException`) carrying the field name and a specific message.
- `AuthorizationException` (a `RuntimeException`) is the other refusal: the input is fine, but
  the signed-in account may not do it.
- Rules: activity dates from 1 January 2000 to one year ahead; durations from 0 to 1,440
  minutes; titles up to 80 characters.

`parseDuration` shows the `NumberFormatException` handling:

```java
int minutes;
try {
    minutes = Integer.parseInt(value);
} catch (NumberFormatException e) {
    if (WHOLE_NUMBER.matcher(value).matches()) {
        // a whole number, but too long to fit in an int: report it as out of range
        throw new ValidationException(FIELD_DURATION, value.startsWith("-")
                ? "Duration must be a valid non-negative whole number. Negative values are not allowed."
                : "Duration cannot be more than " + MAX_DURATION_MINUTES + " minutes (24 hours).");
    }
    throw new ValidationException(FIELD_DURATION,
            "Duration must be a valid non-negative whole number of minutes, for example 45.");
}
if (minutes < 0) {
    throw new ValidationException(FIELD_DURATION,
            "Duration must be a valid non-negative whole number. Negative values are not allowed.");
}
```

`parseDate` explains which part of a date is wrong: letters in the year ("The year ... must
contain digits only (you typed "20a6")..."), a month of 13, a day of 32, the wrong format.
The final conversion uses a strict `LocalDate.parse`, and its `DateTimeParseException` becomes
"2026-02-30 is not a real calendar date (that month does not have day 30)".

### FileHandler, DataBackup, CsvUtil, CsvFormatException, LoadReport
**Purpose:** all file input and output. No controller or screen reads or writes files itself.
- `setAccessPolicy(policy)`: from then on `FileHandler` asks the policy before it opens an
  account's records, removes an account's folder or makes a backup.
- `loadUsers` recognises the old six-column `users.csv`; `saveUsers` keeps a copy of it before
  writing the new format.
- `DataBackup` writes the zip, reads it back and compares checksums before naming it.
- `loadUsers` and `loadWorkspace` read the CSV files. Each row is validated; a bad row is
  skipped and reported in the `LoadReport`, and the damaged file is backed up.
- `saveActivities`, `saveCategories` and `saveGoals` write them.
- `CsvUtil` quotes fields that contain commas, quotes, line breaks or edge spaces, so any
  title or description survives a round trip.
- `CsvFormatException` extends `IOException` and reports the line of an unclosed quote.

Every write is atomic:

```java
public static void writeAtomically(Path target, String content) throws IOException {
    Path directory = target.toAbsolutePath().getParent();
    Files.createDirectories(directory);
    Path temp = Files.createTempFile(directory, target.getFileName().toString() + ".", ".tmp");
    try {
        Files.writeString(temp, content, StandardCharsets.UTF_8);
        moveIntoPlace(temp, target);        // ATOMIC_MOVE, retried if OneDrive holds the file
    } finally {
        Files.deleteIfExists(temp);
    }
}
```

### PasswordUtil
**Purpose:** salted password hashing with the standard Java Cryptography Architecture.
- `generateSalt()` returns 16 random bytes from `SecureRandom`.
- `hash()` uses `PBKDF2WithHmacSHA256` with 600,000 iterations and a 256-bit key.
- `verify()` compares hashes with `MessageDigest.isEqual`, which takes the same time
  whichever byte differs.

```java
public static String hash(char[] password, String saltBase64, int iterations) {
    byte[] salt = Base64.getDecoder().decode(saltBase64);
    PBEKeySpec spec = new PBEKeySpec(password, salt, iterations, KEY_BITS);
    try {
        SecretKeyFactory factory = SecretKeyFactory.getInstance(ALGORITHM);  // PBKDF2WithHmacSHA256
        return Base64.getEncoder().encodeToString(factory.generateSecret(spec).getEncoded());
    } catch (NoSuchAlgorithmException | InvalidKeySpecException e) {
        throw new IllegalStateException("Password hashing is not available on this Java runtime.", e);
    } finally {
        spec.clearPassword();
    }
}
```

### DateUtil, ThemeManager, SampleData
- `DateUtil` defines the week (Monday to Sunday) and month periods and the date and duration
  formats.
- `ThemeManager` installs FlatLaf, the Inter font and the light or dark theme, and provides
  colour tokens to custom components.
- `SampleData` creates the six starter categories, ten sample activities and two sample goals
  for a new account.

---

## Views (`momentum.view`) and components (`momentum.components`)

| Class | Purpose |
|---|---|
| `MainFrame`, `AppShell`, `Sidebar` | The single window, and the signed-in layout (sidebar + `CardLayout` of pages) |
| `AuthPage`, `AuthForm` | The layout and the behaviour all sign-in screens share: the brand panel, the main button, errors, and hashing in a `SwingWorker` |
| `AuthView`, `LoginView`, `RegisterView`, `BrandPanel` | User sign-in and registration, with the Admin Login button |
| `AdminAuthView`, `AdminLoginView`, `AdminSetupView` | Administrator sign-in and the one-time set-up |
| `AdminOverviewView` | Console Overview: nine figures, weekly and monthly chart, status and category distribution, recent records and users |
| `AdminUsersView` | Account table with search, sort and details; activate, deactivate, delete |
| `AdminRecordsView`, `AdminRecordTableModel`, `AdminRecordActions` | Records of all users: filters, search, sort, and the shared create, view, edit, delete and undo flow for the right owner |
| `AdminCategoriesView` | An account selector above the user's own `CategoryView` |
| `AdminAuditView`, `AdminSettingsView` | Audit log with search and filters; version, data folder, counts, theme and backup |
| `HomeView` | Greeting, today's figures, today's activities with tick-off, active goals, recent-activity carousel |
| `DashboardView` | KPI tiles, activity heatmap with year totals and streaks, productive-time chart (days, weeks, months), status and category distribution, donut charts of completed time by category and activities by priority, goal progress, recent records with view, edit and delete |
| `ActivityView`, `ActivityTableModel`, `ActivityDetailsPanel`, `ActivitySearchControls` | The JTable, the details side panel, and the search, status filter and sort controls (shared with the Admin Console). `showCompletedOn(date)` sets an exact date search (binary search) with the Completed filter |
| `ActivityFormDialog`, `ActivityActions` | The create/edit form; the shared create, view, edit, delete and undo flow with confirmations and toasts |
| `GoalView`, `GoalFormDialog` | Goals list, milestones (add, rename, move, complete, remove) and linked activities |
| `CategoryView` | Category table with counts; create, rename, delete, and move-then-delete |
| `SettingsView` | Theme, account, sample data, data folder, shortcuts, about |
| `Card`, `StatCard`, `PageHeader`, `PagePanel`, `ResponsiveLayout` | Layout building blocks; `ResponsiveLayout` stacks columns on narrow windows |
| `ChartPanel`, `BarChart`, `SegmentedBar`, `RankedBarList`, `DonutChart`, `GoalProgressList`, `ProgressIndicator` | Java2D charts and meters with tooltips and empty states; `ChartPanel.indexAt(point)` tells a chart which mark is under the mouse. `DonutChart` draws a ring of slices (2px gaps, 12 o'clock, clockwise) with the total in the middle and a legend of name, value and share; hovering a slice or legend row thickens the slice and shows its share in the middle |
| `ActivityHeatmapChart` | The GitHub-style day grid: squares sized to fit 53 weeks (oldest weeks left out only if even the smallest squares do not fit), month and weekday labels, today outlined, a tooltip per day, a Less–More legend, and a day listener for clicks on days with completions |
| `StyledTable`, `StatusBadge`, `TabularNumbers` | Table look, status pills (always with a text label), aligned digits |
| `FormField`, `DateField`, `SegmentedControl`, `Dialogs`, `Toast`, `EmptyStatePanel`, `Carousel` | Inputs with inline errors, date picker, option switch, dialogs, notifications, empty states, the paging card row |
| `ActivityRow`, `Choice`, `Refreshable`, `NavigationButton` | A clickable row in Home's activity lists (with optional tick button); a drop-down item (record id + label); the `refresh()` interface every page implements; a sidebar item |
| `LineIcon`, `BrandLogo`, `PaintedComponent`, `Ui` | Original outline icons, the tinted logo, accessible base class for painted widgets, style factory methods |
