<div align="center">

<img src="docs/images/banner.png" alt="Momentum: Build better days. Plan activities, reach goals and see your progress." width="100%">

<br><br>

![Java 17+](https://img.shields.io/badge/Java-17%2B-121212?style=for-the-badge)
![Java Swing](https://img.shields.io/badge/UI-Java%20Swing-121212?style=for-the-badge)
![Apache Ant](https://img.shields.io/badge/Build-Apache%20Ant-121212?style=for-the-badge)
![161 tests](https://img.shields.io/badge/JUnit-161%20tests-0B8A1F?style=for-the-badge)

A personal productivity desktop application written in Java.<br>
Built for **CS5003NI Data Structures and Specialist Programming**, Islington College.

**[Features](#features)** &nbsp;·&nbsp;
**[Screenshots](#screenshots)** &nbsp;·&nbsp;
**[Run it](#run-it)** &nbsp;·&nbsp;
**[Algorithms](#data-structures-and-algorithms)** &nbsp;·&nbsp;
**[Architecture](#architecture)** &nbsp;·&nbsp;
**[Documentation](#documentation)**

</div>

## Features

<table>
  <tr>
    <td width="33%" valign="top">
      <h3>Activities</h3>
      Create, view, edit and delete activities. Search, sort and filter them, and undo several changes in a row.
    </td>
    <td width="33%" valign="top">
      <h3>Goals</h3>
      Split a goal into ordered milestones. Progress is worked out from the milestones completed.
    </td>
    <td width="33%" valign="top">
      <h3>Dashboard</h3>
      See completion rate, productive time, charts, streaks and a heatmap of the last year.
    </td>
  </tr>
  <tr>
    <td width="33%" valign="top">
      <h3>Accounts</h3>
      Register and sign in on this computer. Passwords are stored only as salted PBKDF2 hashes.
    </td>
    <td width="33%" valign="top">
      <h3>Admin Console</h3>
      Manage users, records and categories, read the audit log and create backups.
    </td>
    <td width="33%" valign="top">
      <h3>Light and dark</h3>
      Switch theme in Settings. Both the user workspace and the Admin Console support it.
    </td>
  </tr>
</table>

## Screenshots

<table>
  <tr>
    <td width="50%" align="center"><img src="docs/screenshots/03-home-light.png" alt="Home page"><br><b>Home</b></td>
    <td width="50%" align="center"><img src="docs/screenshots/05-activities-light.png" alt="Activities page"><br><b>Activities</b></td>
  </tr>
  <tr>
    <td width="50%" align="center"><img src="docs/screenshots/06-goals-light.png" alt="Goals page"><br><b>Goals</b></td>
    <td width="50%" align="center"><img src="docs/screenshots/24-dashboard-dark.png" alt="Dashboard in dark mode"><br><b>Dashboard, dark theme</b></td>
  </tr>
  <tr>
    <td colspan="2" align="center"><img src="docs/screenshots/52-admin-overview-light.png" alt="Admin Console overview"><br><b>Admin Console</b></td>
  </tr>
</table>

More in [docs/screenshots](docs/screenshots/).

## Run it

You need **JDK 17 or newer** and **Apache Ant 1.10 or newer**. The libraries are already in `lib/`.

```bash
git clone https://github.com/raunak77711/momentum.git
cd momentum
ant run
```

Choose **Create an account** to register. New accounts start with sample activities and goals, which
can be removed in Settings.

| Command | What it does |
|:---|:---|
| `ant run` | Compiles and starts Momentum |
| `ant test` | Runs the 161 JUnit tests |
| `ant ui-test` | Runs 48 checks on the real screens |
| `ant jar` | Builds `dist/Momentum.jar`, started with `java -jar dist/Momentum.jar` |
| `ant benchmark` | Measures sorting, searching, loading and saving |
| `ant clean` | Deletes the build output |

<details>
<summary><b>Set up the administrator</b></summary>

<br>

No administrator password is built in. Do this once on each computer:

1. Start Momentum, press **Admin Login**, then **Set up administrator**.
2. Press **Open data folder** and open `admin-setup-code.txt`.
3. Enter the code, choose a name, username and password, and press **Create administrator**.

</details>

<details>
<summary><b>Where the data is stored</b></summary>

<br>

Records are saved as UTF-8 CSV files in a `data/` folder where the application is started. Git ignores
this folder, so accounts and personal records are not uploaded.

Passwords are stored only as hashes. The other records are not encrypted, so anyone with access to the
folder can read them.

</details>

## Data structures and algorithms

Sorting and searching are written by hand, without `Collections.sort` or similar library calls.

| Algorithm | Used for | Time | Code |
|:---|:---|:---|:---|
| **Merge sort** | Sorting by date, duration or priority | O(n log n) | [SortUtil](src/momentum/util/SortUtil.java) |
| **Binary search** | Exact match on title or date, in sorted data | O(log n) to find the first match | [SearchUtil](src/momentum/util/SearchUtil.java) |
| **Linear search** | Partial match on title, description or date | O(n) records checked | [SearchUtil](src/momentum/util/SearchUtil.java) |

| Structure | Used for | Code |
|:---|:---|:---|
| **ArrayList** | Main list of activities | [Workspace](src/momentum/model/Workspace.java) |
| **LinkedList** | Ordered milestones in a goal | [Goal](src/momentum/model/Goal.java) |
| **Queue** | The five most recently added activities | [RecentActivityQueue](src/momentum/model/RecentActivityQueue.java) |
| **Stack** | Undo for create, update and delete | [Workspace](src/momentum/model/Workspace.java) |
| **HashSet** | Detecting duplicate category names | [Workspace](src/momentum/model/Workspace.java) |

[Why each one was chosen](docs/data-structures-and-algorithms.md)

## Architecture

Momentum follows the Model-View-Controller pattern. Screens never change data or touch files directly.

```mermaid
flowchart LR
    V["View<br>screens and dialogs"] -->|user actions| C["Controller<br>rules and validation"]
    C -->|updates| M["Model<br>activities, goals, users"]
    M -->|change events| V
    C -->|sort, search, save| U["Util<br>algorithms and file handling"]
    U <--> D[("CSV files")]
```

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
└── build.xml           Ant build file
```

## Documentation

| Design | Testing |
|:---|:---|
| [Architecture](docs/architecture.md) | [Unit test results](docs/testing/automated-test-results.md) |
| [Class diagram](docs/diagrams/class-diagram.md) | [User screen checks](docs/testing/ui-walkthrough-results.md) |
| [Class reference](docs/class-reference.md) | [Admin screen checks](docs/testing/admin-ui-walkthrough-results.md) |
| [Roles and administration](docs/roles-and-administration.md) | [Performance results](docs/testing/performance-results.md) |
| [Requirements traceability](docs/requirements-traceability.md) | [Test plan](docs/testing/test-plan.md) |

[See every document](docs/README.md)

## Acknowledgements

- [FlatLaf](https://www.formdev.com/flatlaf/) (Apache License 2.0), the Swing look and feel
- [Inter](https://rsms.me/inter/) (SIL Open Font License 1.1), the typeface
- [JUnit](https://junit.org/) (Eclipse Public License 2.0), used for tests only
- [Claude Code](https://claude.com/claude-code), an AI coding assistant used to plan, write, test
  and document this project; see the [development log](docs/development/development-log.md)

Licence texts are in [lib/licenses](lib/licenses/).
