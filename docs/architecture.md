# Architecture

Momentum follows the **Model-View-Controller (MVC)** pattern. MVC was first described for
Smalltalk-80 (Krasner and Pope, 1988). Each part of the program has one job:

| Layer | Package | Responsibility | Must not |
|---|---|---|---|
| **Model** | `momentum.model` | The data: `Activity`, `Category`, `Goal`, `Milestone`, `User`, `Role`, `AuditEntry`, `UndoAction`, `RecentActivityQueue` and the `Workspace` that holds a user's data in memory. Small immutable records (`DashboardStats`, `AdminStats`, `HomeSummary`, ...) carry calculated results. | import Swing, read files, show messages |
| **View** | `momentum.view` | What the user sees: frames, screens, dialogs, tables. Views collect input and display results. | read or write files, change the Workspace directly, contain business rules |
| **Controller** | `momentum.controller` | Business operations: validate input, check permissions, change the model, save it, record undo steps, calculate statistics, coordinate navigation. | build Swing components (except `NavigationController` and `AdminNavigationController`, which assemble the screens of a session) |
| Utilities | `momentum.util` | Reusable technical code: algorithms (`SortUtil`, `SearchUtil`), `Validator`, `FileHandler`, `DataBackup`, `CsvUtil`, `PasswordUtil`, `DateUtil`, `ThemeManager`, `SampleData`, and the `AccessPolicy` interface | depend on views or controllers |
| Components | `momentum.components` | Reusable, theme-aware Swing widgets (cards, stat tiles, charts, table, sidebar, dialogs) | contain business logic |

The class diagram is in [diagrams/class-diagram.md](diagrams/class-diagram.md) and the main
flows are in [diagrams/sequence-diagrams.md](diagrams/sequence-diagrams.md).

## Two workspaces, one application

The role of the signed-in account decides what opens. Everything runs in the same window,
process and code base:

| | User Workspace | Admin Console |
|---|---|---|
| Sign-in | `AuthView` → `AuthController.login` | `AdminAuthView` → `AuthController.loginAdmin` |
| Navigation | `NavigationController` | `AdminNavigationController` |
| Data | one `Workspace` | `AdminData`: one `Workspace` per user account |
| Record operations | `ActivityController` | `AdminActivityController extends ActivityController` |
| Look | monochrome | ivory, charcoal and sage (`Palette.ADMIN`) |

The console reuses the user's code wherever the job is the same. `ActivityController` and
`CategoryController` have two empty methods, `beforeChange()` and `afterChange(...)`, that are
called around every change. The administrator's subclasses override them to check the
permission and to write the audit log. Validation, saving, rollback and undo are inherited, so
an administrator follows the same rules as the owner. This is the Template Method pattern
(Gamma *et al.*, 1994).

`Session` holds who is signed in, `AuthorizationService` decides what they may do, and
`FileHandler` asks it again, through the `AccessPolicy` interface, before it opens an account's
records. The rules, the set-up of the first administrator, the upgrade of old accounts and the
limits of local files are described in [roles-and-administration.md](roles-and-administration.md).

## One source of truth: the Workspace

After sign-in, `AuthController.openWorkspace` loads the user's files into one `Workspace`
object. It holds:

- the `ArrayList<Activity>` of all activities (the master list)
- the categories, plus a `HashSet<String>` of their normalised names
- the goals, each with a `LinkedList<Milestone>`
- the `RecentActivityQueue` (a `Queue<Activity>` of at most five)
- the `Stack<UndoAction>` of changes that can be undone

The controllers share this one object, so no screen ever works on a stale copy. In the Admin
Console, `AdminData` holds one such `Workspace` for each user account, and every page works on
those same objects. Searching and sorting always work on copies of the list
(`SortUtil.mergeSort` returns a new list), so the master list keeps its insertion order.

## How a change flows through the layers

Every change follows the same five steps, in `ActivityController.createActivity`,
`updateActivity`, `deleteActivity` and `undo` (and similarly in the goal and category
controllers):

1. **Validate.** `Validator` turns the typed text into clean values or throws a
   `ValidationException` that names the field.
2. **Change the model.** For example `workspace.addActivity(...)`.
3. **Save.** `FileHandler.saveActivities(...)` writes the CSV file atomically. If this throws
   an `IOException`, the controller reverses step 2 so memory and disk stay the same, and the
   view shows the reason.
4. **Record the undo step.** `workspace.pushUndo(UndoAction.forCreate(...))`.
5. **Notify.** `workspace.fireDataChanged()` calls every `DataChangeListener`.
   `NavigationController` listens and calls `refresh()` on the visible screen, so the Home
   screen and the Dashboard show new figures straight away.

The view's part is small: it builds an `ActivityForm` from the text fields, calls the
controller, and either closes the dialog or shows the `ValidationException` message under the
named field.

## Navigation and screens

`Main` starts Swing on the Event Dispatch Thread and creates `MainFrame` and
`NavigationController`. The navigation controller:

- shows `AuthView` (sign-in and registration) until a user signs in;
- creates the controllers for that user and the six screens (Home, Dashboard, Activities,
  Goals, Categories, Settings) inside an `AppShell` with the `Sidebar`;
- switches pages with a `CardLayout`, so each page keeps its state (selection, search text);
- installs the keyboard shortcuts (Ctrl+1 to Ctrl+5, Ctrl+, for Settings, Ctrl+N, Ctrl+Z,
  Ctrl+F);
- shows the administrator sign-in when Admin Login is pressed, and hands over to an
  `AdminNavigationController` after a successful administrator sign-in;
- rebuilds the screens after a theme change. On log out it ends the `Session`, forgets every
  controller and screen, and returns to the sign-in screen.

`AdminNavigationController` does the same for the six console pages (Overview, Users, Activity
Records, Categories, Audit Logs, System Settings), with the same shortcuts.

Screens implement `Refreshable`: `refresh()` rereads everything they show from their
controller. Because statistics are recalculated on every refresh, nothing is cached that could
go out of date after an edit or an undo.

## Threads

Swing is single-threaded. Every Swing component is created and changed on the Event Dispatch
Thread (EDT): `Main` uses `SwingUtilities.invokeLater`. The only slow operation is password
hashing (PBKDF2 with 600,000 rounds, about 0.3 s). The four sign-in and registration forms
extend `AuthForm`, which runs it in a `SwingWorker`, so the window stays responsive, and
clears the password `char[]` buffers afterwards. `Session` and `AuditLog` are safe to use from
that background thread (a `volatile` field and `synchronized` methods). File access for one
user's data takes a few milliseconds (see the benchmark), so it runs on the EDT without
visible delay.

## Error handling strategy

| Situation | Exception | Handling |
|---|---|---|
| Invalid input (empty title, bad date, duplicate category ...) | `ValidationException`, which extends `IllegalArgumentException` | Shown under the field concerned; nothing is changed |
| Text where a number is expected (duration "abc") | `NumberFormatException` | Caught in `Validator.parseDuration` and turned into a `ValidationException` with a specific message |
| Impossible date ("2026-02-30") | `DateTimeParseException` | Caught in `Validator.parseDate` and explained ("that month does not have day 30") |
| A file cannot be read or written | `IOException` | Controllers undo the in-memory change; the view shows a friendly dialog. Unreadable rows are skipped and reported once through a `LoadReport`, and the damaged file is backed up |
| A malformed CSV file (unclosed quote) | `CsvFormatException`, which extends `IOException` | Reported with its line number; the file is backed up and the rest of the data still loads |
| A record changed by another action meanwhile (for example deleted) | `IllegalArgumentException` | "This activity no longer exists." |
| Something the signed-in account may not do | `AuthorizationException` | Refused before anything is read or changed; the message says why. In the Admin Console the attempt is logged as Denied |
| Anything unexpected | uncaught `RuntimeException` | `Main` installs a handler that writes the details to `data/momentum-error.log` and shows a plain message, never a stack trace |

## Persistence

`FileHandler` is the only class that reads and writes the data files (`DataBackup` helps it to
copy them into a zip). Accounts are in `users.csv` and the audit log is in `audit-log.csv`.
Each user's data is in their own folder (`data/users/<username>/`), written as UTF-8 CSV (RFC
4180 style quoting, so commas, quotes, line breaks and non-English text are kept exactly).
Every write goes to a temporary file first, which is then moved over the old one
(`writeAtomically`). An interrupted save can therefore never leave half a file. Missing files
mean "no data yet"; empty files load as no records. Damaged rows are skipped with a warning,
and the original file is kept as `<name>.damaged-<timestamp>`.

## Look and feel

`ThemeManager` installs FlatLaf with the light or dark theme from
`resources/themes/Momentum*.properties`, and registers the bundled Inter font. In the Admin
Console it adds `MomentumAdminLight` or `MomentumAdminDark` on top. These files only replace
colours, so both workspaces share every component, size and font. Custom components ask
`ThemeManager` for colour tokens (text, border, surface, success ...) instead of using
hard-coded colours, so a theme switch restyles everything. Screens are built from the reusable
components in `momentum.components` (cards, stat tiles, charts, styled table, form fields,
dialogs), so styling is defined once.
