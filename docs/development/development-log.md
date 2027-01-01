# Development log

A factual record of how Momentum was built, reconstructed from the Git history and the
development session. All of it happened on one Windows 11 laptop on **22 December 2026**,
in one Claude Code session working from the project brief. Times are the Git commit times.

This log records events and decisions only. It contains no personal reflections: what you
learned, found difficult or would do differently must come from you. Add your own entries
(for example the second-PC test) at the end.

## Before the first commit

- Checked the environment: JDK 21.0.12, Ant 1.10.18, VS Code, Git. The only Superpowers skill
  installed was `using-superpowers`, which was read.
- Read the coursework specification in full and mapped its marks to features (now in
  [../requirements-traceability.md](../requirements-traceability.md)).
- Prepared the supplied logo: app icons from 16 to 256 px, and the mark, wordmark and full
  logo used on the sign-in screen and sidebar.
- Downloaded FlatLaf 3.8, the Inter font wrapper 4.1 and the JUnit 6.1.3 console launcher into
  `lib/`, with their licence texts.
- Decided on Java 17 bytecode, CSV files per user, PBKDF2 hashing, one `Workspace` object as
  the single state, and a "validate, change, save, push undo, notify" flow in the controllers.

## Stage 1: core (commit `89a8aec`, 22:31)

**Added:** model classes, hand-written merge sort and searches, validation, CSV persistence,
controllers, the Ant build and 98 JUnit tests.

**Problems found and fixed in this stage:**
- **Wrong duration message.** A huge negative duration such as `-99999999999` overflows `int`;
  the `NumberFormatException` branch reported it as "too large". Fixed with a whole-number
  pattern and a sign check (now TC-VAL-04).
- **Username and date checks.** The username's first-character rule became an explicit a–z
  range check, and a day above 31 now gets its own message.
- **Licences in the jar.** Ant's `zipgroupfileset` could not exclude single entries, and both
  bundled jars contain a file named `META-INF/LICENSE`. The libraries are now added one by one
  and their licences copied under distinct names.
- **Garbled test output.** The PowerShell console garbled JUnit's tree output; the build
  passes `--details-theme=ascii`.
- **Editor errors.** VS Code reported "cannot be resolved" for FlatLaf because the editor's
  workspace root is the parent folder. Ant compiled correctly; `.vscode/settings.json`
  reduces the noise.

## Stage 2: user interface (commit `0228bee`, 23:10)

**Added:** the theme (light and dark), reusable components, Java2D charts, all screens,
`NavigationController`, `Main`, and `ScreenshotTool` (renders every screen to PNG for
inspection).

**Problems found by running the app and inspecting the screenshots, and fixed** (the cause is
given where it was identified):

| Problem | Cause | Fix |
|---|---|---|
| `NullPointerException` when the logo component was created | A plain `JComponent` subclass returns `null` from `getAccessibleContext()` | New base class `PaintedComponent` that supplies an accessible context; every custom-painted component extends it |
| Text looked clipped in screenshots | Screens were rendered at 100% on a 125% display | The tool now renders at the screen's scale |
| Activities table overflowed at 1280 px; the Delete button was hidden | | Default window 1440 px; details panel hides below 1040 px; buttons stack; smaller minimum column widths |
| Activities toolbar overflowed at 1024 px | Filter and sort controls in one row | The groups wrap onto a second row; "Clear" moved to the result line |
| Settings page opened scrolled to the middle | A text area's caret made the scroll pane follow it | `DefaultCaret.NEVER_UPDATE` for read-only paragraphs |
| Dashboard's recent table clipped dates; headers misaligned | | Minimum column widths; header margins; numbers right-aligned |
| Status legend and category names overflowed their cards | | Legend wraps; name column adapts |
| Buttons and drop-downs of different heights in one row | | Shared minimum heights |
| Settings showed the full temporary path, including the Windows username | Raw path displayed | The home folder is shown as `~` |
| Goal delete showed its success message even when the delete failed | Message shown unconditionally | The action reports whether it succeeded first |
| A demo search for "report" found nothing | No sample record contains it | Demo and walkthrough use "run" |

## Stage 3: automated UI walkthrough (commit `40dacbf`, 23:20)

`UiWalkthrough` (`ant ui-test`) drives the real screens: it registers, creates, edits,
deletes, undoes, searches and sorts, checks validation, categories, milestones, keyboard
navigation, resizing, the theme switch, account separation and a restart. It compares what
the screen shows with what was saved.

**Problems in the test tool itself:**
- A click that opens a modal dialog blocks `invokeAndWait`, so those clicks use
  `invokeLater`.
- Some helpers called `invokeAndWait` from code that was already running on the event
  thread, which Swing does not allow; a `showing()` helper now does that work on the event
  thread directly.
- A method reference matched two overloads (`onEdt(tick::doClick)`); it is written as a lambda.

## Stage 4: test case table and benchmark (commit `da11b9c`, 23:26)

- Every JUnit test now carries `@TestSpec` (input data, expected output). `TestReportTool`
  joins these with JUnit's real results into the coursework's test case table.
- `PerformanceBenchmark` times merge sort, binary search (preprocessing and search reported
  separately) and linear search at 100, 1,000 and 10,000 records, and counts comparisons.
- **Bug found:** the first version of the "one lookup" comparison multiplied milliseconds by
  1,000 twice. The sum is now converted once.

## Stage 5: packaging (commit `e22adff`, 23:28)

- The JUnit licence was being copied into the jar although JUnit is not bundled; it is now
  excluded. `.gitattributes` normalises line endings and marks binary files.

## Stage 6: Home carousel and load timing (commit `a63be32`, 23:33)

- The specification asks for a "Recently Added … Carousel". The Home screen's recent list
  became a carousel of cards backed by the same Queue, paging with Previous and Next. It shows
  as many cards as fit (4 at 1440 px, 2 at 1024 px).
- The walkthrough gained UI-24, which checks the carousel order and paging.
- The benchmark now also times loading and saving the data files, because the critical
  analysis asks "how quickly data loads".

## Stage 7: password hashing strength (commit `190618a`, 23:36)

- PBKDF2 iterations raised from 210,000 to 600,000, the current OWASP figure for
  PBKDF2-HMAC-SHA256. Hashing takes about 0.3 s on this laptop and runs off the event thread.
  Each account stores its own count, so older accounts still sign in.
- **Bug found:** after the change, the walkthrough still reported 210,000. javac had inlined
  the old constant into `AuthController`, and the incremental build did not recompile it.
  `ant clean` fixed it, and `ant jar` now always builds from clean.

## Stage 8: documentation and final checks (commits after `190618a`)

- Wrote the documentation set in `docs/`, the README and the resources notes.
- **Gap found while writing the traceability matrix:** no test covered a failed save (the
  `IOException` path). Added TC-ACT-13 and TC-ACT-14: a data folder that cannot be written
  makes every save fail, and the tests check that create, delete and undo leave memory as it
  was. Both passed on the first run; no code change was needed.
- **Bug found while preparing the wireframes:** the Settings screenshots showed the page opened
  356 px down, although a fix had been made in stage 2. A small probe program logged a stack
  trace each time the page scrolled. The cause was `new JTextArea(text)`: its constructor calls
  `select(0, 0)`, which later scrolls the page to the caret. The stage 2 fix (`NEVER_UPDATE`)
  does not cover that. `Ui.paragraph` now creates the area empty, sets the caret policy, then
  sets the text. New walkthrough check UI-25 (every page opens at the top) failed with the old
  code and passes with the fix. Screenshots were regenerated.
- The source logo (`momentum-logo-source.png`) is no longer copied into the build, because no
  code uses it.
- See `git log` for the exact commits.

## Stage 9: activity heatmap (2026-12-23, added after the brief)

- Added a GitHub-style activity heatmap to the Dashboard: completed activities per day for
  this week and the 52 weeks before it, with the year's total, active days, and the current
  and longest streaks. `DashboardController.getActivityHeatmap` groups completed activities by
  date in a `HashMap` (one pass), then walks the days once to build the squares and the
  longest streak. New classes: `ActivityHeatmap`, `HeatmapDay`, `ActivityHeatmapChart`.
- Shades use one green hue (green already means "completed"), five steps per theme as tokens
  `Momentum.heatmap0`–`heatmap4`. Each step was checked to be clearly lighter or darker than
  the next (OKLab lightness differences of 9 to 15 in both themes).
- Clicking a green square opens Activities with an exact (binary) date search and the
  Completed filter (`NavigationController.openCompletedOn`, `ActivityView.showCompletedOn`).
- Tests: TC-DASH-07..11 (period, counts, shades, current and longest streak) and walkthrough
  check UI-26, which finds the square by its tooltip and clicks it. UI-26 was first run with
  the click handler switched off and failed as expected; with it on, all 26 checks passed.
- **Layout fixes found in the first screenshots:** the four figures above the grid were
  stretched across the card (a `BoxLayout` gives spare width to panels), so they now sit in a
  left-aligned `FlowLayout`. The squares stopped short of the card's right edge at 1440 × 900,
  so the largest square size was raised from 18 to 20 px.
- New screenshots `18-dashboard-minimum-size-full-light.png` (all 53 weeks fit at 1024 × 680)
  and `19-activities-heatmap-day-light.png` (the result of clicking a day); the others were
  regenerated.

## Stage 10: donut charts on the Dashboard (2026-12-23, added after the brief)

- Added a row of two donut charts between "Productive time" and "Activities by category":
  **Time by category** (completed minutes per category, total in the middle) and **Activities
  by priority** (High, Medium, Low counts of all activities). Both show data the Dashboard did
  not show before, so nothing is repeated. New component `DonutChart`; the ellipsis helper
  `fit` moved from `RankedBarList` into `ChartPanel` so both charts share it.
- `DashboardController.getDashboardStats` counts priorities in the same single pass over the
  activities, and builds `categoryTimeStats` (categories with completed time, most minutes
  first) with `SortUtil.mergeSort`.
- Colours stay monochrome: one grey ramp per theme, tokens `Momentum.chartSeries1`–`5`. Darkest
  (light theme) or brightest (dark theme) is the largest share or High priority, matching the
  priority badges. The ramp was checked with a palette validator: every step is clearly apart
  from the next, and the faintest step still has 2.4:1 (light) and 2.5:1 (dark) contrast with
  the card. A first attempt with `#d4d4d4` / `#3a3a3a` as the faintest step failed that check.
- More than five categories with time: the first four keep their own slice and the rest are
  added together as "n other categories".
- Tests: TC-DASH-12 (priority counts) and TC-DASH-13 (time by category). `ant test` 107 of 107,
  `ant ui-test` 26 of 26. New screenshot `29-dashboard-full-dark.png` (the whole Dashboard in
  the dark theme); the others were regenerated.

## Stage 11: roles and the Admin Console (2026-12-29, version 1.1.0)

Built in one Claude Code session from a written upgrade brief. The work is on the Git branch
`feature/admin-console`.

**Baseline.** Before any change: 107 of 107 JUnit tests and 26 of 26 walkthrough checks passed.
The heatmap and donut charts of stages 9 and 10 were not committed yet, so they were committed
unchanged (`bca27f8`, tag `baseline-before-admin`).

**Decisions:**
- **Extend, do not copy.** `ActivityController` and `CategoryController` got two empty hooks
  (`beforeChange`, `afterChange`). The administrator's subclasses add the permission check and the
  audit entry, and inherit everything else.
- **Two checks.** The rules are in `AuthorizationService`. Controllers ask it, and `FileHandler`
  asks it again through the small interface `AccessPolicy`.
- **One-time set-up code** in a file, instead of a built-in administrator password.
- **The search and sort steps** moved from `ActivityController.query` to the generic
  `SearchPipeline`, so both workspaces run the same algorithms.
- **The four sign-in forms** share `AuthForm` and `AuthPage`, which replaced repeated code in
  `LoginView` and `RegisterView`.
- **Migration** changes only `users.csv`, keeps the old file, and runs once.

**Problems found and fixed:**

| Problem | Cause | Fix |
|---|---|---|
| Registering `sam.` opened the records of `sam` (existing bug) | Windows ignores dots at the end of a folder name | Such usernames are refused, and names that lead to the same folder count as duplicates (TC-SEC-05, TC-SEC-06) |
| The line naming the algorithm lost its beginning on the Activities page (existing bug) | The label could not shrink, so the layout pushed its start out of view | The label shrinks and only its end is cut. New check UI-27 failed with the old layout and passes now |
| Delete and other destructive buttons in dialogs had the normal button colour (existing bug) | The style of the dialog's default button overrode the red "danger" style | Red colours for the default state added to both themes |
| Titles in the records table were cut at 1024 x 680 | Eight columns in a narrow window | ID and Category are hidden below 800 px; both are in the record's details |
| "Private" in the sign-in texts was no longer true | An administrator can now see the records | The texts were changed |

**The migration was tried on a copy** of the real data folder: the account kept its password hash,
salt, name and creation date, its 11 records were readable, and the kept copy of the old file was
identical to the original. The copy was then deleted. The real folder was not touched.

**Tests:** 54 new JUnit tests (TC-ADM, TC-SEC, TC-USR, TC-REC, TC-OVR, TC-AUD, TC-BAK, TC-MIG) and
the 21 checks of `AdminWalkthrough`. Recorded results: `ant test` 161 of 161, `ant ui-test`
27 of 27 and 21 of 21. `ant ui-test` and `ant screenshots` now run the user and administrator
tools at the same time. The benchmark was measured again.

---

## Your entries

| Date | What you did | Result / evidence |
|---|---|---|
| | | |
