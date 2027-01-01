# Manual test checklist

The specification says: "Ensure that your program operates correctly on at least two different
PCs prior to submission." Everything automated so far ran on **one** computer (Windows 11,
JDK 21.0.12, 125% display scaling). The checks below need a person, a second PC, or both.

Fill in the blank columns yourself while testing. Write what actually happened; if a check
fails, describe it and note the fix. Attach screenshots as evidence for the report.

**Second PC details** (fill in):

| Item | Value |
|---|---|
| Computer (make / model, or "college lab PC") | |
| Operating system and version | |
| Java version (`java -version`) | |
| Ant version (`ant -version`), if building there | |
| Screen resolution and display scaling | |
| Date tested | |
| Tested by | |

---

## A. Setting up on the second PC

| ID | Check | Steps | Expected | Actual | Pass/Fail |
|---|---|---|---|---|---|
| M-01 | Java is new enough | Run `java -version` | Version 17 or later | | |
| M-02 | Build from a clean copy | Clone the repository (or copy the project without `build/`, `dist/` and `data/`), then run `ant clean`, `ant compile`, `ant test`, `ant jar` | Each ends with BUILD SUCCESSFUL; 161 tests pass | | |
| M-03 | Run through Ant | `ant run` | Sign-in window opens with the logo and Inter font | | |
| M-04 | Run the jar from a terminal | `java -jar dist/Momentum.jar` | Same window; a `data` folder appears in the current folder after the first registration | | |
| M-05 | Run the jar by double-clicking | Copy `Momentum.jar` to a folder such as Desktop\Momentum test, double-click it | The app opens. Note where the `data` folder was created | | |
| M-06 | Path with spaces | Run the jar from a folder whose name contains spaces | Works the same | | |
| M-07 | First start with no data | Delete or rename the `data` folder, start the app | Opens without an error; registering creates new files | | |

## B. Main flows on the second PC

| ID | Check | Steps | Expected | Actual | Pass/Fail |
|---|---|---|---|---|---|
| M-10 | Register and sign in | Register a new account, sign out, sign in again | Works; a wrong password shows "Incorrect username or password." | | |
| M-11 | Sample data | Look at Home and Dashboard of the new account | 10 sample activities (marked "Sample"), 6 categories, 2 goals; Dashboard shows "Total activities" 10 | | |
| M-12 | Create, edit, delete, undo | Add an activity; edit it; delete it (confirm); press Undo three times | Each step updates the table, Home and Dashboard at once; undo brings records back in reverse order | | |
| M-13 | Validation messages | In the activity form type duration `abc`, then `-5`; date `2026-02-30`; leave the title empty | A clear message under each field; nothing is saved | | |
| M-14 | Binary search | Activities → Exact match → Title → type `Morning run` | Every activity with that exact title; the line above the table names binary search and shows its time | | |
| M-15 | Linear search | Contains → All fields → type `run` | Every activity with "run" in the title, description or date | | |
| M-16 | Sort | Sort by Date, Duration and Priority, each ascending then descending | Table order changes correctly | | |
| M-17 | Categories | Add " fitness " (with spaces); add "Music practice"; try deleting a used category | Duplicate refused; new one added; used one cannot be deleted without moving its activities | | |
| M-18 | Goals and milestones | Add a goal with 3 milestones; reorder them; tick one | Order changes; progress shows 33% | | |
| M-19 | Persistence after restart | Close the app completely and start it again | Every change from M-12 to M-18 is still there; the username is filled in | | |
| M-20 | Two accounts | Register a second account | It sees only its own records | | |
| M-21 | Dark theme | Settings → switch to dark, then back | All screens readable in both themes; the data is unchanged | | |

### Admin Console

Do these after M-20, so that there are two ordinary accounts.

| ID | Check | Steps | Expected | Actual | Pass/Fail |
|---|---|---|---|---|---|
| M-40 | Your existing data after the upgrade (the PC you used before) | Make a copy of `data` first. Start version 1.1.0 and sign in with your existing account | Your password works and all records are there. `data` contains `users.csv.before-roles-…` | | |
| M-41 | Set up the administrator | Admin Login → Set up administrator → Open data folder → open `admin-setup-code.txt` → type the code, a name, a username and a password | The folder opens. The Admin Console appears. The code file is gone | | |
| M-42 | Sign-ins are separate | Log out. Try your ordinary account at Admin Login, then the administrator account at the normal sign-in | Both are refused with a clear reason | | |
| M-43 | Overview | Compare "Activity records" with the sum of both users' Dashboards | The numbers are equal | | |
| M-44 | Manage a user's record | Activity Records → New record for the second user; edit it; delete it; Undo; log out and sign in as that user | Every step works; the user sees the record | | |
| M-45 | Deactivate and activate | Users → deactivate the second user; try to sign in as them; activate them again | Sign-in is refused with the reason, then works again with all records | | |
| M-46 | Delete an account | Register a third account for this test. Users → Delete → type a wrong name, then the right one | Refused first; then the account and its folder are gone | | |
| M-47 | Audit log | Audit Logs after M-41 to M-46 | One entry for each change, the refused sign-in marked Denied, no passwords | | |
| M-48 | Backup | System Settings → Create backup; open the zip | It contains `users.csv` and the `users` folder | | |
| M-49 | Look and feel | View all console pages in light and dark, large and at the smallest window size | Readable, nothing cut off, clearly part of Momentum | | |

## C. Things automated tests cannot judge (any PC)

| ID | Check | Steps | Expected | Actual | Pass/Fail |
|---|---|---|---|---|---|
| M-30 | Real keyboard: shortcuts | Press Ctrl+1 … Ctrl+5, Ctrl+, (comma), Ctrl+N, Ctrl+F, Ctrl+Z on physical keys | Home, Dashboard, Activities, Goals, Categories, Settings; new activity form; search box; undo. Ctrl+Z inside a text field does not undo a record | | |
| M-31 | Real keyboard: forms and tables | In the activity form use Tab, Ctrl+Enter (save), Esc (cancel). In the table use the arrow keys, Enter (open), Delete. In the date field press Alt+Down | The focus ring is visible; each key does what it says | | |
| M-32 | Mouse: hover and focus | Hover over buttons, table rows, sidebar items and Home cards | Clear hover state; tooltips on icon buttons | | |
| M-33 | Drag-resize the window | Drag the window edge from full screen down to the smallest size, and maximise it | Layout reflows (Dashboard tiles go from 4 columns to 2; the details panel hides); nothing is cut off at the minimum size | | |
| M-34 | 100% display scaling | Windows Settings → Display → Scale 100%, restart the app | Text and icons sharp, nothing overlaps | | |
| M-35 | 150% display scaling | Scale 150%, restart the app | Usable on a laptop screen at 1366×768 or 1920×1080 | | |
| M-36 | Screen reader (optional) | Turn on Windows Narrator (Ctrl+Win+Enter), move through the sign-in form and the sidebar | Fields and buttons are announced by name | | |
| M-37 | Visual review | Look at every screen in light and dark | Consistent spacing; no clipped text; colours used only for status | | |
| M-39 | Mouse: activity heatmap | On the Dashboard, point at several squares of the activity heatmap, including today's (outlined) and an empty one; then click a green square and an empty one | Each square shows its date and figures in a tooltip; the pointer becomes a hand only over green squares; clicking a green square opens Activities with that date, Exact match, Date and Completed, listing the same number of records as the tooltip; clicking an empty square does nothing | | |
| M-38 | Data folder in OneDrive | If the project is inside OneDrive, check whether `data/` is synced | Decide whether to use `-Dmomentum.data.dir` to keep data outside OneDrive | | |

## D. Evidence to collect for the report

- [ ] A screenshot of the app running on the second PC, with the PC's name or Settings visible.
- [ ] A screenshot of `ant test` ending in BUILD SUCCESSFUL on the second PC.
- [ ] A screenshot of the Admin Console on the second PC, set up with its own code.
- [ ] Screenshots of VS Code, the terminal running Ant, and Git or GitHub, for the "Coursework
      Development: tools" section. These must be your own screenshots.
- [ ] If anything failed and you fixed it, a short note of what happened and the fix, for
      the "System breakdown" part of the critical analysis.
