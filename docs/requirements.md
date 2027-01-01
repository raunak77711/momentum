# Momentum: introduction, problem statement and requirements

## 1. Introduction

### Title
**Momentum: a personal growth and productivity management system** ("Build better days.")

### Purpose
Momentum helps one person organise daily activities, work towards personal goals and
understand their progress. Its philosophy is *small actions, meaningful progress*. Each
recorded activity is a small action, goals give those actions a direction, and statistics
calculated from the records show whether the effort adds up.

It is also the system-development part of the CS5003NI coursework. It shows the MVC
architecture, a Swing user interface, the required data structures (ArrayList, LinkedList,
Queue, Stack and HashSet), hand-written merge sort, binary search and linear search,
validation, exception handling and file persistence, each used for a real purpose.

### Intended audience
- Students who juggle lectures, coursework, revision and personal commitments, and want to
  see where their time goes.
- Early-career professionals and self-learners who are building a routine (for example
  programming practice, reading or fitness) and want a simple record of it.
- Anyone who prefers a private, offline desktop tool to an online service.

It is a local application for one computer. Several people can have accounts on it, and each user
sees only their own records. One administrator account can manage the accounts and records
stored on that computer.

### Aim
To provide a calm, private and reliable desktop tool that turns daily activities into visible
progress towards personal goals.

### Objectives
1. Let users create, view, edit and delete activity records, with validation that explains
   every mistake, and undo the last changes one step at a time.
2. Let users find records quickly: exact search with binary search (title or date) and
   partial search with linear search (title, description or date).
3. Let users order records with merge sort by date, duration or priority, in either direction.
4. Show a Home screen and a Dashboard whose figures are calculated from the stored records and
   updated straight after every change.
5. Let users set goals with ordered milestones and track progress automatically.
6. Keep each user's data separate and persistent across restarts, using only local files.
7. Present all of this in a consistent, accessible and keyboard-friendly interface that works
   on a small laptop screen.
8. Give an administrator a separate console to manage the accounts, activity records and
   categories of this computer, with permissions checked and changes logged.

## 2. Problem statement

People who try to build better routines usually rely on one of these:

- **Paper planners and notebooks.** Easy to start, but they cannot add up time, search old
  entries or show trends. Progress has to be estimated by flicking through pages.
- **Spreadsheets.** Flexible, but every total, filter and chart has to be built and maintained
  by hand. Nothing stops invalid entries such as text in a duration column, impossible dates
  or a misspelt category, and an accidental deletion cannot easily be traced and undone.
- **General to-do list apps.** Good at ticking tasks off, but a ticked task usually
  disappears. They rarely record how long something took or link a task to a longer-term goal.
  Many depend on an online account and synchronise personal data to a cloud service, which
  not every user wants.
- **Habit trackers.** Track whether something was done, not how much time went into it, and
  usually do not connect habits to goals with ordered steps.

As a result, three things that belong together are kept apart: what someone did today, how
much time it took, and what it was for. The user also has to do the analysis themselves.

**How Momentum addresses this**

| Problem | Momentum's approach |
|---|---|
| Totals and trends must be calculated by hand | Dashboard and Home figures are calculated from the stored records every time they are shown: completed time per day, week and month, completion rate, distribution by status and category |
| Tasks are not connected to goals | Activities can be linked to a goal; goals have ordered milestones and progress calculated from the completed ones |
| Invalid or inconsistent entries | Central validation with specific messages: impossible dates, negative or non-numeric durations, duplicate categories and future-dated completed activities are rejected |
| Mistakes are hard to reverse | Multi-level undo of create, update and delete, restoring the record's position |
| Old entries are hard to find | Exact search (binary search) and partial search (linear search) over title, description and date, with filters and sorting |
| Personal data leaves the computer | Local UTF-8 files only, no network access; passwords stored as salted hashes; one folder per user |
| A shared computer needs someone to look after its accounts | A separate Admin Console with its own sign-in, permission checks and an audit log |
| Cluttered or tiring interfaces | A quiet monochrome design with colour used only for status, plus light and dark themes |

## 3. Functional requirements

| ID | Requirement |
|---|---|
| FR-01 | A new user can register with a name, username and password (confirmed). Invalid input is explained next to the field concerned. |
| FR-02 | A registered user can sign in; wrong details give one general message; the user can log out. |
| FR-03 | Each user sees and changes only their own records. |
| FR-04 | The user can create an activity with title, optional description, category, date, duration in minutes, priority (Low, Medium, High), status (Planned, In Progress, Completed) and an optional goal. A unique ID and the creation time are assigned automatically. |
| FR-05 | The user can view an activity's full details. |
| FR-06 | The user can edit an activity. |
| FR-07 | The user can delete an activity after confirming. |
| FR-08 | The user can undo create, update and delete operations, several times in a row, most recent first. |
| FR-09 | The user can search exactly by title (ignoring case) or by date using binary search; every matching record is returned. |
| FR-10 | The user can search partially in title, description, date or all three using linear search. |
| FR-11 | The user can sort activities by date, duration or priority, ascending or descending, using merge sort. |
| FR-12 | The user can filter activities by category and by status. |
| FR-13 | The Home screen shows a personal welcome, the date, today's activities, completed and pending counts, today's completion percentage, active goals, the five most recently added activities and a quick-add button. |
| FR-14 | The Dashboard shows the total, completed and pending activities, total completed time, this week's and this month's productive time, the completion rate, the distribution by category and by status, the five most recently added activities, goals and their progress, and a weekly/monthly chart. It allows creating, viewing, editing and deleting records. |
| FR-15 | The user can create, edit and delete goals, and add, rename, reorder, complete and remove milestones. Goal progress is calculated from completed milestones. |
| FR-16 | The user can create, rename and delete categories. Duplicate names (ignoring case and extra spaces) are rejected; the number of activities per category is shown; a category in use cannot be deleted unless its activities are moved first. |
| FR-17 | All records are saved to local files and are still there after the application restarts. |
| FR-18 | New accounts receive demonstration records once; they are marked Sample and can be removed. |
| FR-19 | The user can switch between a light and a dark theme. |
| FR-20 | Every account has the role User or Administrator. Registration always creates a User. Accounts from earlier versions become Users and keep their password and records. |
| FR-21 | An administrator signs in through a separate Admin Login. An ordinary account is refused there, and an administrator is refused at the user sign-in. |
| FR-22 | The first administrator is set up once per computer with a one-time code from the data folder. No administrator password is built in. |
| FR-23 | The administrator sees an Overview calculated from the stored records: users, records by status, completion rate, productive time in total, per week and per month, category distribution, and the latest records and users. |
| FR-24 | The administrator can search, sort, view, activate, deactivate and delete ordinary accounts. Deleting needs explicit confirmation. The last administrator cannot be removed. |
| FR-25 | The administrator can create, view, edit, delete and undo activity records of any user, filter them by user, category, status and date, and search and sort them. The owner is always shown. |
| FR-26 | The administrator can manage the categories of each account under the same rules as the user. |
| FR-27 | Administrative changes, administrator sign-ins and refused attempts are written to an audit log that can be searched and filtered. |
| FR-28 | The administrator can see the version, data location and counts, change the theme and create a local backup. |

FR-20 to FR-28 were added in version 1.1.0. The coursework specification asks for an Admin
Dashboard; the separate roles and sign-in are a design enhancement, not a requirement of the
specification.

## 4. Non-functional requirements

| ID | Requirement |
|---|---|
| NFR-01 | **Technology:** Java, Swing, Apache Ant and MVC; builds and runs from the command line with `ant`; bytecode compatible with Java 17. |
| NFR-02 | **Security:** passwords are never stored in plain text (PBKDF2-HMAC-SHA256 with a random 16-byte salt per account); private data is excluded from version control; permissions are checked in the controllers and again before files are opened. Files are not protected from someone with direct access to the computer's disk. |
| NFR-03 | **Reliability:** missing, empty or damaged data files do not crash the application; damaged rows are skipped, reported to the user and the original file is backed up; files are replaced atomically. |
| NFR-04 | **Usability:** clear, specific messages; confirmation before destructive actions; keyboard shortcuts and full keyboard operation; visible focus. |
| NFR-05 | **Responsiveness:** usable from 1024 x 680 upwards; layouts rearrange instead of clipping. Slow work (password hashing) runs off the Event Dispatch Thread. |
| NFR-06 | **Performance:** searching and sorting 10,000 records completes in well under a second (measured: [testing/performance-results.md](testing/performance-results.md)). |
| NFR-07 | **Maintainability:** strict package separation (model, view, controller, util, components); reusable components; meaningful names and comments; no duplicated business logic. |
| NFR-08 | **Portability:** no absolute paths; one jar with all runtime dependencies; data folder configurable. |
| NFR-09 | **Accessibility:** status is never shown by colour alone (labels and icons accompany colour); custom-painted components expose accessible names. |
| NFR-10 | **Integrity of results:** statistics are calculated from stored records, never hard-coded. |

## 5. Scope of version 1

Version 1 deliberately leaves out cloud synchronisation, mobile apps, social features,
reminders and notifications, AI features and third-party APIs. These are listed as future work
in [critical-analysis.md](critical-analysis.md).
