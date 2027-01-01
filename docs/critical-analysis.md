# Critical analysis: supporting material

Material for report sections 7 (Critical Analysis) and 8 (Conclusion and Future
Recommendations). It records facts: problems that really occurred, measured performance and
limitations that really exist. Your own evaluation and reflection must be written by you.

## 1. System breakdown: key issues met during development

The full list, with causes and fixes, is in
[development/development-log.md](development/development-log.md). The most instructive ones:

| Issue | What went wrong | How it was solved | Lesson for the report |
|---|---|---|---|
| Crash when the logo was drawn | `NullPointerException`: a plain `JComponent` subclass returns `null` from `getAccessibleContext()` | `PaintedComponent` base class that supplies an accessible context | Custom Swing components need accessibility support added on purpose |
| Stale value after a constant changed | javac inlines `static final` constants into the classes that use them; Ant's incremental build did not recompile `AuthController`, so new passwords still used 210,000 iterations | `ant clean`; `ant jar` now always builds from clean | Incremental builds can hide changes; release builds should be clean |
| Layout broke at small window sizes | The Activities toolbar and table overflowed at 1024 and 1280 px, hiding the Delete button | Toolbar groups wrap; the details panel hides below 1040 px | Test the minimum supported size, not just the default |
| Settings opened half-scrolled | A read-only `JTextArea`'s caret moved the scroll pane | `DefaultCaret.NEVER_UPDATE` | Default component behaviour can surprise in read-only use |
| Wrong message for a huge negative duration | `-99999999999` overflows `int`, so it reached the `NumberFormatException` branch and was called "too large" | Check the sign before choosing the message | Exception handling must still give the right explanation |
| Settings page opened half-scrolled, even after a first fix | `new JTextArea(text)` calls `select(0, 0)`, which schedules a "scroll the caret into view". The earlier fix (`NEVER_UPDATE`) only stops caret moves caused by text changes, so a paragraph lower on the page still pulled it down while it was being built | Found when reviewing the screenshots for the wireframes. A probe printed the stack trace of every scroll and pointed at `DefaultCaret.repaintNewCaret`. Paragraphs are now created empty, the caret policy set, then the text set. New check UI-25 proves every page opens at the top; it failed with the old code (Settings at 356 px) and passes now | A fix should be tested against the exact symptom; read the stack trace instead of guessing |
| A username could open another account's folder | Found while adding roles. Windows ignores dots at the end of a folder name, so registering `sam.` opened the folder of `sam`, and the new account saw that user's records | Reproduced with a small program first. Usernames may no longer end with a dot, two names that lead to the same folder count as duplicates, and names in `users.csv` that lead outside the users folder are refused. TC-SEC-05 and TC-SEC-06 cover it | Rules based on text (are the names equal?) must match what the file system does with that text |
| The algorithm line lost its beginning | On the Activities page the line that names the algorithm and its times was cut at the **start** when space was short ("ry search for title…") | The label may now shrink, and only its end is cut. UI-27 failed with the old layout and passes now | Look at the text in the screenshots, not only at the layout |
| Unwritable data folder was never tested | Code for the `IOException` rollback existed but no test proved it | TC-ACT-13 and TC-ACT-14 make every save fail and check that memory is unchanged | Traceability reviews find test gaps |

**About screenshots.** The specification asks for screenshots of the issues. Screenshots of
the faulty states were not kept when the problems were fixed. Only the fixed screens exist,
in [screenshots/](screenshots/). If you want a "before" image, you would have to recreate the
fault deliberately on a separate branch and label it clearly as a reconstruction.

## 2. Evaluation: SWOT

| Strengths | Weaknesses |
|---|---|
| Every coursework feature implemented and tested: 161 JUnit tests and 48 checks of the real screens (27 for the user, 21 for the administrator), all passing | Tested on one Windows PC only so far |
| Hand-written merge sort and binary search, measured: about 27 comparisons to search 10,000 records, close to the theoretical 2 log₂ n | Undo history lives in memory only: it is lost at sign-out and restart, and covers activities, not goals or categories |
| Data structures chosen for real jobs (undo stack, recent queue, ordered milestones, duplicate set) | Data files are plain CSV: readable by anyone with access to the computer (only passwords are protected, by hashing) |
| Safe persistence: atomic file replacement, rollback on failed saves, damaged files backed up and reported | The data folder depends on where the app is started from (see Limitations) |
| Passwords salted and hashed with PBKDF2-HMAC-SHA256 (600,000 iterations) | Binary search re-sorts a copy for each search instead of reusing a sorted copy |
| Consistent, original interface: light and dark themes, keyboard shortcuts, responsive layout | Not tested with a screen reader or on other operating systems |
| Roles checked in two places (controllers and file access), with an audit log of administrative changes | Roles are enforced only inside Momentum: someone who can edit the files can change a role or the audit log |

| Opportunities | Threats |
|---|---|
| Export (CSV, PDF reports) and import from other tools | Folders synced to the cloud, such as OneDrive, may upload `data/` with personal records |
| Reminders and scheduled or recurring activities | Running two copies on the same data folder: the last save wins |
| Optional encryption of the data files with a key derived from the password | Users of phone and web apps may expect sync across devices |
| Sync between devices in a later version | Swing is maintained but receives few new features, so modern UI effects take more work |

## 3. Comparison with existing kinds of system

This compares general kinds of tool, not named products, so that nothing is claimed about a
specific product that was not tested.

| Existing approach | Typical problem | How Momentum addresses it |
|---|---|---|
| Paper planner or notebook | No totals or search; past weeks are hard to review | Weekly and monthly totals, charts, search and sort over all records |
| Spreadsheet | Statistics need formulas the user maintains; no validation; easy to break | Statistics calculated automatically; every input validated with clear messages |
| To-do list app | Records tasks but rarely how long they took, or progress towards goals | Duration per activity, productive-time charts, goals with milestone progress |
| Cloud productivity service | Needs an account and internet, and stores personal data on a third-party server | Works offline; data stays on the computer; local accounts with hashed passwords |
| Several separate apps (tasks, goals, time) | Information is scattered and not linked | Activities, goals and categories in one place, with activities linked to goals |

## 4. Performance metrics

All figures are from [testing/performance-results.md](testing/performance-results.md)
(recorded run of 29 December 2026, 22:02). The method is described there: fixed random data,
warm-up, median of 11 runs. Times vary between runs and computers; the comparison counts
do not.

**How fast searches are (10,000 records):**

| Operation | Measured | Complexity |
|---|---|---|
| Binary search, exact title, on sorted data | 0.66 µs per search, 26.8 comparisons | O(log n + k) |
| Preprocessing for that search (merge sort by title) | 5.0 ms | O(n log n) |
| Linear search, part of a title | 0.51 ms per search, 10,000 records examined | O(n × m) |
| Linear search, all fields | 1.37 ms per search | O(n × m) |
| Merge sort by date | 2.3 ms, 126,509 comparisons (n log₂ n = 132,877) | O(n log n) |

**How quickly data loads:**

| Records | File size | Load at sign-in | Save after a change |
|---:|---:|---:|---:|
| 100 | 11.5 KB | 2.9 ms | 4.2 ms |
| 1,000 | 115.8 KB | 5.8 ms | 5.2 ms |
| 10,000 | 1,176.5 KB | 25.6 ms | 22.7 ms |

Sign-in also verifies the password with PBKDF2 at 600,000 iterations. Measured separately on
the same laptop: 271–323 ms for the first hash in a new Java process (five runs), and about
171 ms (median of 7) once the JVM has warmed up. This delay is deliberate, to slow down
password guessing. It runs in a background `SwingWorker`, so the window stays responsive.

**Interpretation.**
- Every operation a user can trigger finishes in well under the roughly 100 ms that feels
  instant, except the deliberate password hashing.
- For one lookup, sorting first costs more than a linear search (5.0 ms against 0.51 ms at
  10,000 records). Binary search pays off when the sorted copy is reused for many searches.
  This is why "preprocessing" and "search" are reported separately.

## 5. Limitations (genuine, at the time of writing)

1. **Tested on one computer only.** The specification requires two; see
   [testing/manual-test-checklist.md](testing/manual-test-checklist.md).
2. **Undo is not persistent** and covers activity create, update and delete only. Category,
   goal and milestone changes cannot be undone. Removing the sample data clears the history.
3. **Roles protect the application, not the files.** Anyone who can open the data folder can
   read the records and edit `users.csv` or the audit log. The number of sign-in attempts is
   not limited. See [roles-and-administration.md](roles-and-administration.md), section 7.
4. **Data folder location.** The `data` folder is created in the folder the app is started
   from. Starting the jar by double-click and from a terminal in another folder can therefore
   use two different data folders. `-Dmomentum.data.dir` fixes the location.
5. **No protection against two running copies** on the same data folder; the last save wins.
6. **Whole-file saves.** Each change rewrites the user's activity file: 23 ms at 10,000
   records, but this would not scale to very large histories.
7. **Multi-file saves are not one transaction.** Each file is replaced atomically, but a save
   that writes two files (for example removing the sample data) can fail after the first
   file. The second file is then out of date. The loader repairs what it can at the next
   sign-in (missing goal links are cleared; the recent queue is rebuilt). The rare
   "Remove sample data" failure is not rolled back in memory, unlike every other change.
8. **Plain-text data.** Activity records are not encrypted.
9. **No password reset or change.** A forgotten password means a new account; there is no
   recovery for local accounts. The administrator cannot reset passwords either.
10. **Dates are typed as YYYY-MM-DD** (a calendar picker is also available); other regional
    formats are not accepted.
11. **`Stack`** is a legacy synchronised class. `ArrayDeque` would be the modern choice; `Stack`
    was kept because the coursework names it.
12. **Accessibility** has keyboard access and accessible names, but has not been tested with
    a screen reader.
13. **One administrator.** The app cannot add a second one, change a role, manage other users'
    goals, or restore a backup (the zip is unpacked by hand).
14. **The Admin Console loads every account's records at sign-in.** That suits a few accounts on
    one computer. Its loading time with many accounts has not been measured.

## 6. Future recommendations

- Keep the sorted copy for binary search until the data changes, so repeated exact searches
  skip the O(n log n) step.
- Save the undo history, and extend undo to goals and categories.
- Store data in the user's profile folder by default (for example `%APPDATA%\Momentum`), so it
  never depends on where the app was started.
- Add a file lock so a second copy of the app opens read-only.
- Optional encryption of the data files; password change, and a reset by the administrator.
- More than one administrator, and restoring a backup from inside the app.
- Storage on a server, so that roles protect the data itself and not only the application. Only
  controllers call `FileHandler`, so the screens would not have to change.
- Recurring activities, reminders, and CSV/PDF export of reports.
- A lightweight embedded database (for example SQLite) if records grow far beyond 10,000.
- Packaging with `jpackage` as a Windows installer that includes its own Java runtime.
