<div align="center">

<img src="resources/images/app-icon-128.png" alt="Momentum logo" width="96">

# Momentum

**Build better days.** A personal productivity desktop application in Java Swing.

![Java 17+](https://img.shields.io/badge/Java-17%2B-121212)
![Swing](https://img.shields.io/badge/UI-Swing-121212)
![Apache Ant](https://img.shields.io/badge/Build-Apache%20Ant-121212)
![MVC](https://img.shields.io/badge/Architecture-MVC-121212)

</div>

Momentum helps a person plan daily activities, work towards goals made of ordered milestones,
and see their progress through statistics calculated from their own records.

Built for **CS5003NI Data Structures and Specialist Programming** (Islington College, BSc Computing).

![Momentum dashboard](docs/screenshots/04-dashboard-light.png)

## Contents

- [Features](#features)
- [Getting started](#getting-started)
- [Data structures and algorithms](#data-structures-and-algorithms)
- [Project structure](#project-structure)
- [Testing](#testing)
- [Data storage](#data-storage)
- [Documentation](#documentation)
- [Acknowledgements](#acknowledgements)

## Features

### User workspace

| Area | What it does |
|---|---|
| **Accounts** | Local registration and sign-in with salted PBKDF2 password hashes |
| **Home** | Today's activities, completion percentage, active goals and recent activities |
| **Dashboard** | Key figures, charts and a year-long activity heatmap with streaks |
| **Activities** | Create, view, edit and delete, with multi-level undo, search, sort and filters |
| **Goals** | Ordered milestones that can be added, renamed, reordered and completed |
| **Categories** | Create, rename and delete, with duplicate names rejected |
| **Settings** | Light and dark themes, sample data removal and keyboard shortcuts |

### Admin Console

Administrators sign in separately to manage user accounts, activity records and categories,
view overall statistics, read the audit log and create backups.

<table>
  <tr>
    <td><img src="docs/screenshots/05-activities-light.png" alt="Activities page"></td>
    <td><img src="docs/screenshots/06-goals-light.png" alt="Goals page"></td>
  </tr>
  <tr>
    <td><img src="docs/screenshots/24-dashboard-dark.png" alt="Dashboard in dark mode"></td>
    <td><img src="docs/screenshots/52-admin-overview-light.png" alt="Admin Console overview"></td>
  </tr>
</table>

## Getting started

**You need** JDK 17 or newer and Apache Ant 1.10 or newer. All libraries are included in `lib/`.

```
git clone https://github.com/raunak77711/momentum.git
cd momentum
ant run
```

Choose **Create an account** to register. A new account starts with sample activities and goals,
which can be removed in Settings.

To build a single runnable file:

```
ant jar
java -jar dist/Momentum.jar
```

<details>
<summary><b>Setting up the administrator</b></summary>

<br>

No administrator password is built in. Do this once on each computer:

1. Start Momentum, press **Admin Login**, then **Set up administrator**.
2. Press **Open data folder** and open `admin-setup-code.txt`.
3. Enter the code, choose a name, username and password, and press **Create administrator**.

</details>

## Data structures and algorithms

Sorting and searching are written by hand, without `Collections.sort` or similar library calls.

| Structure or algorithm | Used for | Source |
|---|---|---|
| `ArrayList` | Main list of activities | [Workspace.java](src/momentum/model/Workspace.java) |
| `LinkedList` | Ordered milestones in a goal | [Goal.java](src/momentum/model/Goal.java) |
| `Queue` | The five most recently added activities | [RecentActivityQueue.java](src/momentum/model/RecentActivityQueue.java) |
| `Stack` | Undo for create, update and delete | [Workspace.java](src/momentum/model/Workspace.java) |
| `HashSet` | Detecting duplicate category names | [Workspace.java](src/momentum/model/Workspace.java) |
| Merge sort | Sorting by date, duration or priority | [SortUtil.java](src/momentum/util/SortUtil.java) |
| Binary search | Exact search by title or date | [SearchUtil.java](src/momentum/util/SearchUtil.java) |
| Linear search | Partial search by title, description or date | [SearchUtil.java](src/momentum/util/SearchUtil.java) |

The reasons for each choice are in
[Data structures and algorithms](docs/data-structures-and-algorithms.md).

## Project structure

```
momentum/
├── src/momentum/
│   ├── Main.java       Entry point
│   ├── model/          Data classes and in-memory state
│   ├── view/           Screens and dialogs
│   ├── controller/     Business rules, validation and access control
│   ├── components/     Reusable Swing components
│   └── util/           Sorting, searching, validation and file handling
├── test/momentum/      JUnit tests and reporting tools
├── resources/          Images and theme files
├── lib/                Libraries and their licences
├── docs/               Design, testing and screenshots
├── data/               Local user data (not in version control)
└── build.xml           Ant build file
```

## Testing

| Command | What it does |
|---|---|
| `ant test` | Runs the 161 JUnit tests |
| `ant ui-test` | Runs 48 checks on the real screens |
| `ant benchmark` | Measures sorting, searching, loading and saving |
| `ant clean` | Deletes the build output |

Recorded results: [unit tests](docs/testing/automated-test-results.md) ·
[user screens](docs/testing/ui-walkthrough-results.md) ·
[admin screens](docs/testing/admin-ui-walkthrough-results.md) ·
[performance](docs/testing/performance-results.md)

## Data storage

Records are saved as UTF-8 CSV files in a `data/` folder where the application is started.
Git ignores this folder, so accounts and personal records are not uploaded.

Passwords are stored only as hashes. The other records are not encrypted, so anyone with access
to the folder can read them.

## Documentation

| Document | Contents |
|---|---|
| [Architecture](docs/architecture.md) | How the MVC layers work together |
| [Class diagram](docs/diagrams/class-diagram.md) | Classes and their relationships |
| [Class reference](docs/class-reference.md) | Description of each class |
| [Requirements traceability](docs/requirements-traceability.md) | Each requirement mapped to code and tests |
| [Roles and administration](docs/roles-and-administration.md) | Sign-in, permissions and administrator set-up |
| [Full index](docs/README.md) | Every document |

## Acknowledgements

- [FlatLaf](https://www.formdev.com/flatlaf/) (Apache License 2.0), the Swing look and feel
- [Inter](https://rsms.me/inter/) (SIL Open Font License 1.1), the typeface
- [JUnit](https://junit.org/) (Eclipse Public License 2.0), used for tests only
- [Claude Code](https://claude.com/claude-code), an AI coding assistant used to plan, write, test
  and document this project; see the [development log](docs/development/development-log.md)

Licence texts are in [lib/licenses/](lib/licenses/).
