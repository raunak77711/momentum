# Requirements traceability matrix

This matrix maps every requirement of the coursework specification (CS5003NI, Task A, 1st sit
2026–27) and the main requirements of the project brief to the feature, class and method that
implement it, the tests that check it, and the evidence.

**Test IDs:**
- `TC-…` are the JUnit tests in [testing/automated-test-results.md](testing/automated-test-results.md).
- `UI-…` are the walkthrough checks of the real screens in
  [testing/ui-walkthrough-results.md](testing/ui-walkthrough-results.md).
- `AUI-…` are the same kind of checks for the Admin Console, in
  [testing/admin-ui-walkthrough-results.md](testing/admin-ui-walkthrough-results.md).
- Screenshots are in [screenshots/](screenshots/).

**Status:**
- **Done:** implemented and checked by the tests named.
- **Done, see note:** implemented, but the specification's wording needed interpreting; the
  note explains how.
- **Manual:** cannot be verified on this computer by Claude Code; the person submitting must
  do it (see [testing/manual-test-checklist.md](testing/manual-test-checklist.md)).

The specification's scenario is a Personal Expenses Management System. It asks students for an
original idea that does not follow the scenario. Momentum records activities instead of expenses, so:

| Specification term | Momentum equivalent |
|---|---|
| expense | activity |
| amount spent | duration in minutes |
| how much is spent per week/month | completed (productive) minutes per week and per month |

---

## 1. Coursework Task A: system requirements

### MVC architecture (5 marks)

| # | Requirement (specification wording) | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A1.a | The system follows MVC | Three packages with one job each; views call controllers only; controllers own the business rules; models hold data | `momentum.model`, `momentum.view`, `momentum.controller`; `Workspace` is the single state | All TC-ACT, TC-CAT, TC-GOAL tests drive controllers without any UI | [architecture.md](architecture.md), [diagrams/class-diagram.md](diagrams/class-diagram.md) | Done |
| A1.a.i | Model manages the data of records | Activity, Category, Goal, Milestone, User, UndoAction, Workspace | `Workspace.addActivity`, `removeActivity`, `insertActivity` | TC-DS-01..03 | class-reference.md, Model | Done |
| A1.a.ii | View built with JFrame displays the list, adding, and searching by title, description and date | One `MainFrame extends JFrame`; Activities page with table, form dialog and search panel | `MainFrame`, `ActivityView`, `ActivityFormDialog` | UI-04, UI-12, UI-13 | `05-activities-light.png`, `10-…`, `11-…`, `12-…` | Done |
| A1.a.iii | Controllers coordinate model and view for CRUD, sorting and searching | `ActivityController` performs CRUD and the filter, search and sort pipeline | `createActivity`, `updateActivity`, `deleteActivity`, `undo`, `query`; `SearchPipeline.run` | TC-ACT-01..14 | [diagrams/sequence-diagrams.md](diagrams/sequence-diagrams.md) | Done |

### Frontend design and development (5 marks)

| # | Requirement | Feature | Classes | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A2.a | Simple, user-friendly Swing UI with a JFrame and sections such as Home, list display, edit/update form, sorting/searching panel | Sidebar app with Home, Dashboard, Activities (table + search/sort toolbar + details panel), activity form, Goals, Categories, Settings; light and dark theme; responsive layout | `AppShell`, `Sidebar`, `HomeView`, `ActivityView`, `ActivityFormDialog`, `ThemeManager`, `ResponsiveLayout` | UI-17 (keyboard navigation), UI-18 (resize), UI-19 (theme), UI-25 (pages open at the top); the same for the Admin Console in AUI-04, AUI-16, AUI-17 | screenshots 01–29, 40 and 50–80; [wireframes/](wireframes/) | Done |

### Appropriate data structures (5 marks)

| # | Requirement | Where it is used | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A3.a | ArrayList | Master list of activity records (add, get, set, remove, traverse) | `Workspace.activities`; `DashboardController.getDashboardStats` traverses it | TC-DS-01 | [data-structures-and-algorithms.md](data-structures-and-algorithms.md) §1 | Done |
| A3.a | LinkedList | Ordered milestones of a goal (insert, remove, traverse, rearrange) | `Goal.milestones`; `insertMilestone`, `removeMilestone`, `moveMilestone`, `getProgressPercent` | TC-GOAL-01..04, TC-GOAL-06, UI-16 | §2 | Done |
| A3.a | Queue | Five most recently added activities, FIFO, oldest removed when a sixth arrives | `RecentActivityQueue` (`Queue<Activity>` = `ArrayDeque`); `add`, `rebuild`, `restore` | TC-QUE-01..04, TC-ACT-06, UI-10, UI-24 | §3 | Done |
| A3.a | Stack | Undo of create, update and delete, several steps deep | `Workspace.undoStack` (`Stack<UndoAction>`); `ActivityController.undo` | TC-DS-03, TC-ACT-03..07, UI-09, UI-10 | §4 | Done |
| A3.a | Lists (general) | Plus a HashSet for normalised category names (duplicate checks) | `Workspace.categoryNames`; `isCategoryNameTaken` | TC-DS-02, TC-CAT-01..03 | §5 | Done |

### Admin dashboard (10 marks)

Two screens answer this requirement (see note 1). The **Admin Console** is for the
administrator and covers the records of every account on the computer. The **Dashboard** in the
User Workspace gives each user the same kind of figures for their own records.

**Admin Console**

| # | Requirement | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A4.a | Real-time data | Every figure is recalculated from the stored records when a page is shown and after every change | `AdminDashboardController.getStats`; `AdminData.fireDataChanged` | TC-OVR-01, TC-OVR-04, TC-REC-13, AUI-03, AUI-05 (records 20→21) | `52-admin-overview-light.png`, `58-admin-overview-full-light.png` | Done |
| A4.a | At least 5 data loaded when the screen opens, using an appropriate data structure | All stored records are read into one `ArrayList` per account, kept in a `HashMap` by owner. Each registered user's ten demonstration records are stored once, at registration; opening the console never adds any. With no user account the console shows zero, not invented figures | `AdminData.loadAll`, `getAllRecords` | TC-OVR-05, AUI-03 (20 records of two accounts) | `52-…`, `54-admin-records-light.png` | Done |
| A4.b | Manage all records: create, update, delete, view details | Activity Records page: create for a chosen user, view, edit, delete with confirmation, undo; filters by user, category, status and date | `AdminRecordsView`, `AdminRecordActions`, `AdminActivityController`, `RecordManagementController.query` | TC-REC-01..07, AUI-05..07 | `54-…`, `60-admin-record-owner-light.png`, `63-admin-record-details-light.png` | Done |
| A4.b | Total number of records | "Activity records" tile; Completed, In progress, Planned; completion rate; registered users | `AdminStats` | TC-OVR-01, AUI-03 | `52-…` | Done |
| A4.b | Recently added records | The five latest records of all users, through a `Queue`; the latest five accounts | `AdminDashboardController.recentRecords`, `recentUsers` | TC-OVR-03, AUI-03 | `58-…` | Done |
| A4.b | How much per week/month | "This week" and "This month" tiles; chart of all users' productive time by week or month | `AdminStats.weekMinutes`, `monthMinutes`, `weeklySeries`, `monthlySeries` | TC-OVR-01, AUI-03 | `52-…`, `58-…` | Done |
| (added) | Category distribution over all accounts | Equal names of different accounts are added up in a `HashMap` | `AdminDashboardController.rank` | TC-OVR-02 | `58-…` | Done |

**Dashboard of the User Workspace**

| # | Requirement | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A4.a | Real-time data | Every figure is recalculated from the stored records on each refresh; screens refresh after every create, update, delete and undo | `DashboardController.getDashboardStats`; `Workspace.fireDataChanged` | TC-DASH-02, TC-DASH-05, UI-04 (Dashboard total changes 10→11) | `04-dashboard-light.png`, `13-dashboard-full-light.png` | Done |
| A4.a | At least 5 data loaded when the screen opens, using an appropriate data structure | 10 demonstration activities (marked "Sample") are stored once for each new account; the dashboard reads them from the ArrayList and shows the 5 newest from the Queue | `SampleData`, `AuthController.openWorkspace`, `RecentActivityQueue` | TC-AUTH-05, UI-03 | `04-dashboard-light.png` | Done |
| A4.b | Manage all records: create, update, delete, view details | "New activity" button; recent-records table with View details, Edit and Delete (with confirmation); Undo. The full list of records is on the Activities page, one click away in the sidebar | `DashboardView`, `ActivityActions` (shared with Activities and Home) | UI-07, UI-08 use the same `ActivityActions` flow | `13-dashboard-full-light.png` | Done, see note 1 |
| A4.b | Total number of records | "Total activities" tile, plus Completed, Pending, Completion rate | `DashboardStats.totalActivities()`, `completedCount()` etc. | TC-DASH-01, TC-DASH-02 | screenshot 04 | Done |
| A4.b | Recently added records | "Recently added" table of the Queue's five entries | `DashboardStats.recentActivities()` | TC-QUE-01, UI-10 | screenshot 13 | Done |
| A4.b | How much per week/month | "This week" (Monday–Sunday) and "This month" tiles; bar chart with Days, Weeks and Months modes | `DashboardController` weekly and monthly totals; `dailySeries`, `weeklySeries`, `monthlySeries` | TC-DASH-03 | screenshots 04, 13, 24 | Done |
| (brief) | Status, category and goal visualisations | Status bar, category ranking, goal progress meters; donut charts of completed time by category and of activities by priority | `SegmentedBar`, `RankedBarList`, `DonutChart`, `GoalProgressList`; `DashboardStats.categoryTimeStats()`, `highPriorityCount()` etc. | TC-DASH-04, TC-DASH-12, TC-DASH-13 | screenshots 13, 18, 29 | Done |
| (added) | Activity heatmap (GitHub-style), added on 2026-12-23 after the brief | Grid of completed activities per day for the last 53 weeks; year total, active days, current and longest streak; a tooltip per day; clicking a day opens its completed activities (exact date search, Completed filter) | `DashboardController.getActivityHeatmap`, `currentStreak`; `ActivityHeatmap`, `HeatmapDay`; `ActivityHeatmapChart`; `NavigationController.openCompletedOn`; `ActivityView.showCompletedOn` | TC-DASH-07..11, UI-26 | screenshots 13, 18, 19, 24 | Done (hover and click with a real mouse: manual checklist) |

### Search feature (5 marks)

| # | Requirement | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A5 | Find records by title or date using binary search | "Exact match" search mode: a copy is merge-sorted by the key, then lower-bound and upper-bound binary searches return every match. Same comparator for sort and search; titles ignore case; the master list is not changed. The Admin Console searches the records of all users with the same code | `SearchPipeline.run`; `SearchUtil.binarySearchAll`, `lowerBound`, `upperBound` (`binarySearchByTitle` and `binarySearchByDate` call `binarySearchAll` for a plain activity list) | TC-SRCH-01..08, TC-ACT-09, TC-ACT-10, TC-REC-08, UI-12, AUI-08 | `10-activities-binary-search-light.png`, `59-admin-records-binary-search-light.png`; [testing/performance-results.md](testing/performance-results.md) §2 | Done |

### Sort feature (5 marks)

| # | Requirement | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A6 | Ascending or descending by amount or date, with the most applicable algorithm | Hand-written, stable merge sort; sort by Date, Duration (the "amount") or Priority, ascending or descending | `SortUtil.mergeSort`, `sortActivities`, comparators `BY_DATE`, `BY_DURATION`, `BY_PRIORITY` | TC-SORT-01..11, TC-ACT-08, TC-REC-10, UI-14, AUI-09 | performance-results.md §1 (O(n log n) growth, comparison counts) | Done |

### Home screen (5 marks)

| # | Requirement | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| A7.a | Welcome message and summary statistics | "Good morning, <name>", today's date; today's activities, completed, pending, today's completion %, this week's time; quick add; active goals; recent-activity carousel | `HomeView`; `DashboardController.getHomeSummary`, `greeting` | TC-DASH-06, UI-11, UI-24 | `03-home-light.png`, `14-home-full-light.png` | Done |

### Other program requirements (10 marks)

| # | Requirement | Feature | Classes and methods | Tests | Evidence | Status |
|---|---|---|---|---|---|---|
| O1 | No duplicate categories | Names are trimmed, inner spaces collapsed, case ignored; checked against a HashSet | `Category.normalize`, `Workspace.isCategoryNameTaken`, `CategoryController.addCategory`, `renameCategory` | TC-CAT-01, TC-CAT-03, UI-15 | `07-categories-light.png` | Done |
| O1 | Date valid within a reasonable range; title not empty | Dates from 2000-01-01 to one year ahead; completed activities cannot be in the future; empty titles rejected | `Validator.parseDate`, `validateActivityDate`, `validateTitle` | TC-VAL-01, TC-VAL-06..10, UI-06 | `12b-activity-form-validation-light.png` | Done |
| O1 | Clear error message for every invalid input | Inline message under the field, naming the field and the fix | `ValidationException` (field + message), `FormField` | TC-VAL-*, TC-AUTH-04, UI-01, UI-05, UI-06 | screenshot 12b | Done |
| O1 | No negative numbers ("expenses" = duration) | Duration 0–1,440 whole minutes | `Validator.parseDuration` | TC-VAL-04, TC-VAL-05, UI-05 | screenshot 12b | Done |
| O1 | NumberFormatException when converting strings to integers | Caught in `parseDuration` and turned into a friendly message | `Validator.parseDuration` | TC-VAL-03, UI-05 | [class-reference.md](class-reference.md), Validator | Done |
| O1 | IOException for file read/write errors | A failed save rolls the change back and shows a message; malformed or unreadable files are reported, backed up and skipped; `CsvFormatException extends IOException` | `ActivityController.commit`, `undo`; `FileHandler.loadWorkspace`, `writeAtomically` | TC-ACT-13, TC-ACT-14, TC-FILE-04, TC-FILE-05, TC-CSV-04 | [architecture.md](architecture.md), error handling | Done |
| (brief) | DateTimeParseException, IllegalArgumentException | Impossible dates (e.g. 30 February); `ValidationException extends IllegalArgumentException` | `Validator.parseDate`; `ValidationException` | TC-VAL-08, TC-VAL-15 | | Done |
| O2 | Java naming conventions; comments; separate classes and methods | camelCase methods, PascalCase classes, UPPER_CASE constants; Javadoc on every class; 129 source files | whole `src/` | | [class-reference.md](class-reference.md) | Done |
| O3 | OOP; reusable, modular code; separate Category, Expense and Controller classes | `Category`, `Activity` (the expense equivalent) and one controller per job. Inheritance: the administrator's controllers extend the user's. Shared UI pieces (`StatCard`, `Card`, `FormField`, `ActivityActions`) avoid repeated code. Encapsulation: private fields, unmodifiable views | `Category`, `Activity`, `*Controller`, `momentum.components` | | [diagrams/class-diagram.md](diagrams/class-diagram.md) | Done |
| O4 | Clear, specific messages when registering, e.g. letters in a year field | Registration reports the first wrong field in form order (name with digits, username rules, weak password, mismatch). Registration has no date field, so the "year" guidance appears in the activity and goal date fields | `AuthController.register`, `Validator.validateUsername`, `validatePassword`, `parseDate` | TC-AUTH-04, TC-VAL-06, TC-VAL-12..14, UI-01 | `02-register-light.png` | Done, see note 2 |
| O5 | Recently added carousel; KPIs for each week/month; a Queue for recently added | Home carousel of the Queue's five entries (pages with Previous/Next); week and month KPI tiles and chart on the Dashboard; this week's time on Home | `Carousel`, `RecentActivityCard`, `HomeView.fillRecent`, `RecentActivityQueue` | TC-QUE-01..04, UI-24, TC-DASH-03 | screenshots 03, 14, 17 | Done |
| O6 | Search by title, description and date; linear search for partial matches | "Contains" search mode with a field choice (Title, Description, Date, All fields), case-insensitive | `SearchUtil.linearSearch`, `SearchPipeline.run` | TC-SRCH-09..13, TC-ACT-11, TC-REC-09, UI-13, AUI-08 | `11-activities-linear-search-light.png` | Done |

**Note 1, "admin".** The specification asks for an Admin Dashboard that manages all records. It
does not ask for user roles or a separate administrator login. Momentum adds both as a design
enhancement, so that "manage all records" has a clear meaning: the administrator manages every
account's records in the Admin Console, while each user's Dashboard covers only their own
records. Users cannot reach each other's records (TC-AUTH-06, TC-SEC-01, UI-22).

**Note 2, "year field".** The specification's example mentions registration, but asking for
a date at registration would collect personal data the app does not need. The same guidance
is given wherever a date is entered. Typing `20a6-12-01` gives "The year in date must contain
digits only (you typed "20a6"). Enter a four-digit year such as 2026." (TC-VAL-06).

### Important details

| # | Requirement | How it is met | Evidence | Status |
|---|---|---|---|---|
| D1 | Mandatory Java, Swing and Ant | Java 17 bytecode built with JDK 21; Swing with FlatLaf; Ant `build.xml` with clean, compile, run, test, jar | `build.xml`; [development/build-and-environment.md](development/build-and-environment.md) | Done |
| D2 | Works on at least two different PCs | Built and tested on one Windows 11 laptop only. The jar is portable: no absolute paths; data goes in a `data` folder inside the folder the app is started from (or `-Dmomentum.data.dir`) | [testing/manual-test-checklist.md](testing/manual-test-checklist.md) | **Manual:** second PC still to do |
| D3 | Viva attendance | |   | Manual |

---

## 2. Coursework Task B (report) and Task C (milestones): supporting material

| Report section | Material in this repository | Status |
|---|---|---|
| 1. Introduction (title, purpose, audience, aims, objectives) | [requirements.md](requirements.md) §1 | Draft material |
| 2. Problem statement | [requirements.md](requirements.md) §2 | Draft material |
| 3. Wireframes alongside prototype designs | [wireframes/](wireframes/), [screenshots/](screenshots/) | Done (see wireframes README for dates) |
| 4. Class diagram and class descriptions with snippets | [diagrams/class-diagram.md](diagrams/class-diagram.md), [class-reference.md](class-reference.md) | Done |
| 5. Test case table (ID, description, input, expected, actual) covering functional, validation and exception testing | [testing/automated-test-results.md](testing/automated-test-results.md), [testing/ui-walkthrough-results.md](testing/ui-walkthrough-results.md), [testing/admin-ui-walkthrough-results.md](testing/admin-ui-walkthrough-results.md), [testing/test-plan.md](testing/test-plan.md) | Done (generated from real runs) |
| 6. Coursework development: tools, usage, evidence; algorithm implementation | [development/build-and-environment.md](development/build-and-environment.md), [development/development-log.md](development/development-log.md), [data-structures-and-algorithms.md](data-structures-and-algorithms.md) | Material done; **your own screenshots of the tools still needed** |
| 7. Critical analysis: system breakdown, SWOT, comparison, performance metrics | [critical-analysis.md](critical-analysis.md), [testing/performance-results.md](testing/performance-results.md) | Material done; screenshots of the original bugs were not kept (stated there) |
| 8. Conclusion and future recommendations | [critical-analysis.md](critical-analysis.md), Limitations and Future work | Material only: the personal reflection must be your own |
| 9. References | [references.md](references.md) | Done |
| 10. Appendices | screenshots, diagrams, generated reports | Done |
| Milestone 1: wireframes, Ant project with MVC and UI, CRUD with full validation | wireframes, `build.xml`, `src/`, TC-ACT, TC-VAL, UI-04..10 | Done |
| Milestone 2: sorting and searching algorithms; final project and report | SortUtil, SearchUtil, TC-SORT, TC-SRCH, performance-results.md | Done (report writing is yours) |

---

## 3. Project brief: requirements beyond the specification

| Brief section | Requirement | Classes | Tests | Status |
|---|---|---|---|---|
| 02 | Ant targets clean, compile, run, test, jar from a terminal; bundled libraries; no absolute paths | `build.xml`, `lib/` | Run on 2026-12-22 (see build-and-environment.md) | Done |
| 04 | Monochrome FlatLaf theme, Inter font, outline icons, light and dark mode | `ThemeManager`, `LineIcon`, `Ui` | UI-19; screenshots | Done (dark mode inspected in screenshots only) |
| 06 | Login and registration, show/hide password, salted hashing (PBKDF2-HMAC-SHA256, 600,000 iterations), no plain-text passwords, separate data per user, logout | `LoginView`, `RegisterView`, `Ui.passwordField` (FlatLaf reveal button), `AuthController`, `PasswordUtil` | TC-AUTH-01..06, TC-PWD-01..03, TC-FILE-07, UI-01, UI-02, UI-20..22 | Done |
| 07 | Home refreshes after changes; no hard-coded statistics | `HomeView`, `NavigationController` refresh | UI-11 | Done |
| 08 | Empty datasets, no division by zero; week and month defined | `DashboardController`, `DateUtil` | TC-DASH-01, TC-DASH-03 | Done |
| 08 | Demonstration records stored once, not added on every start | `Workspace.sampleDataSeeded` in `meta.properties` | TC-AUTH-05, UI-03, UI-23 | Done |
| 09 | Activity fields (ID, title, description, category, date, duration, priority, status, goal, created) | `Activity` | TC-FILE-01 | Done |
| 09 | Delete confirmation; table selection kept in step with the data | `ActivityActions.delete`, `ActivityView` | UI-08, UI-09 | Done |
| 10 | Goals: create, edit, delete; milestones add, edit, remove, reorder, complete; zero milestones = 0% | `GoalController`, `GoalView` | TC-GOAL-01..07, UI-16 | Done |
| 11 | Categories create, rename, delete; usage counts; no deletion while used (or move first) | `CategoryController`, `CategoryView` | TC-CAT-01..06 | Done |
| 13 | Queue consistent after edits, deletes and restart; undo keeps queue, dashboard and files consistent | `RecentActivityQueue.rebuild`, `restore`; `ActivityController.undo` | TC-ACT-06, TC-QUE-02, TC-QUE-03, UI-10, UI-23 | Done |
| 14 | Merge sort tested on empty, single, duplicate, sorted and reverse-sorted data; no library sort | `SortUtil` | TC-SORT-01..05 | Done |
| 15 | Binary search: same comparator, all duplicates, master list unchanged; preprocessing timed separately | `SearchUtil`, `QueryResult` | TC-SRCH-02, TC-SORT-09, performance-results.md §2 | Done |
| 17 | UTF-8; commas, quotes, line breaks; missing, empty and malformed files; safe replacement | `FileHandler`, `CsvUtil` | TC-FILE-01..06, TC-CSV-01..05 | Done |
| 17 | Private data out of the repository | `.gitignore` ignores `data/*` except its README | `git check-ignore -v data/users.csv` | Done |
| 19 | Benchmarks at 100, 1,000 and 10,000 records; load time | `PerformanceBenchmark` | [testing/performance-results.md](testing/performance-results.md) | Done (one PC) |
| 19 | Window resizing; navigation | `ResponsiveLayout`, `NavigationController` | UI-17, UI-18 | Done (programmatic; physical drag-resize is in the manual checklist) |
| 21 | Documentation set and viva guide | `docs/` | | Done |

---

## 4. Roles and Admin Console upgrade (version 1.1.0)

These requirements come from the student's own upgrade brief of December 2026, not from the
coursework specification. The design is described in
[roles-and-administration.md](roles-and-administration.md).

| Requirement | Classes and methods | Tests | Status |
|---|---|---|---|
| Admin Login button and a separate administrator sign-in; no public administrator registration | `LoginView`, `AdminAuthView`, `AdminLoginView` | AUI-01; `01-…`, `50-admin-login-light.png` | Done |
| Roles USER and ADMIN; registration always creates a USER | `Role`, `User.getRole`, `AuthController.register`, `AccountRegistry.addUser` | TC-ADM-01 | Done |
| Only an ADMIN account passes the administrator sign-in | `AuthController.loginAdmin` | TC-ADM-05..07, AUI-13 | Done |
| The user sign-in does not open the console | `AuthController.login` | TC-ADM-08, AUI-14 | Done |
| First administrator without a built-in password | `AuthController.beginAdminSetup`, `setUpAdministrator`; `AdminSetupView` | TC-ADM-02..04, TC-ADM-11, AUI-02 | Done |
| Existing accounts become USER; nothing is lost | `AccountRegistry.load`, `FileHandler.loadUsers`, `saveUsers` | TC-MIG-01..04 | Done |
| No way to raise a role | `AccountRegistry` (no such method), `FileHandler.readNumberedAccount` | TC-SEC-04, TC-MIG-04 | Done |
| Checks in the controllers | `AuthorizationService.requireAdmin`, `AdminOperations.run` | TC-SEC-02, TC-SEC-03 | Done |
| Checks in the data access; users reach only their own records | `AccessPolicy`, `FileHandler.openUserDir` | TC-SEC-01, TC-SEC-05..07 | Done |
| Sign-out clears the session | `Session.end`, `NavigationController.logout` | TC-ADM-09, AUI-21 | Done |
| Accounts: search, sort, view, activate, deactivate, delete with confirmation | `UserManagementController`, `AdminUsersView` | TC-USR-01..05, AUI-11, AUI-12, AUI-15, AUI-19 | Done |
| The last administrator is protected | `AccountRegistry.protectLastAdministrator`, `UserManagementController.requireOrdinaryAccount` | TC-USR-06, AUI-11 | Done |
| No hash, salt or password is shown | `AccountSummary` has no such field | TC-ADM-10, AUI-11 | Done |
| Records of all accounts: CRUD, filters, search, sort, visible owner | `AdminActivityController`, `RecordManagementController`, `AdminRecordsView` | TC-REC-01..10, TC-REC-13, AUI-05..09 | Done |
| Categories per account; duplicates refused; safe deletion | `AdminCategoryController`, `AdminCategoriesView` | TC-REC-11, TC-REC-12, AUI-10 | Done |
| Audit log with search and filters | `AuditLog`, `AuditController`, `AdminAuditView` | TC-AUD-01..03, AUI-20 | Done |
| System settings and a local backup | `AdminSettingsView`, `BackupController`, `DataBackup` | TC-BAK-01, TC-BAK-02, AUI-18 | Done. Restoring is a manual step outside the app |
| Failed saves and interrupted operations | `AccountRegistry.saveAndUse`, `UserManagementController.deleteAccount`, `FileHandler.finishInterruptedDeletions` | TC-USR-07, TC-USR-08, TC-REC-04, TC-MIG-03, TC-MIG-05 | Done |
| Ivory, charcoal and sage console; light and dark; resizable | `MomentumAdminLight.properties`, `MomentumAdminDark.properties`, `ThemeManager.switchPalette` | AUI-16, AUI-17; screenshots 50–80 | Done (appearance judged from screenshots) |
| User Workspace unchanged | all existing classes | the 107 earlier TC tests, UI-01..27 | Done |
