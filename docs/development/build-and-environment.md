# Tools, build and environment

Material for report section 6 ("Coursework Development"). For each tool: what it is, how it
was used in this project, and what evidence exists. The specification asks for screenshots
as evidence. **The screenshots of the tools must be taken by you**; the only images in this
repository are screenshots of the application itself, rendered by `ant screenshots`.

## Development computer

| Item | Value (checked 22 December 2026) |
|---|---|
| Operating system | Windows 11 Pro |
| Display | 125% scaling |
| JDK | Oracle JDK 21.0.12 LTS (`java -version`) |
| Apache Ant | 1.10.18 (`ant -version`) |
| Visual Studio Code | 1.151.1 (`code --version`) |
| Git | 2.56.0.windows.4 (`git --version`) |

## Tools

| Tool | What it is | How it was used | Evidence |
|---|---|---|---|
| **Java (JDK 21)** | The language and its development kit | All application code; the standard library supplies the collections (`ArrayList`, `LinkedList`, `ArrayDeque`, `Stack`, `HashSet`), `java.time`, `java.nio.file` and PBKDF2 hashing (`javax.crypto`) | `src/`; `java -version` output |
| **Java Swing** | Java's built-in desktop UI toolkit | Every screen: `JFrame`, `JTable`, `JDialog`, layout managers. Custom Java2D painting for the charts, icons and cards | `src/momentum/view`, `src/momentum/components`; screenshots |
| **Apache Ant** | Build tool driven by an XML file | `build.xml` compiles, runs, tests, packages the jar, writes the test report, runs the benchmark and UI walkthrough, and renders screenshots | `build.xml`; terminal output of the commands below |
| **FlatLaf 3.8** | Open-source Swing look and feel (Apache 2.0) | Modern base styling; customised with Momentum's monochrome colours in `ThemeManager`; light and dark | `lib/flatlaf-3.8.jar` |
| **Inter font 4.1** (FlatLaf wrapper) | Open-source typeface (SIL OFL 1.1) | All text, with tabular digits for statistics | `lib/flatlaf-fonts-inter-4.1.jar` |
| **JUnit 6.1.3** | Java unit-testing framework (EPL 2.0) | 161 automated tests, run by `ant test`; used only for testing, not included in the jar | `lib/test/`; [testing/automated-test-results.md](../testing/automated-test-results.md) |
| **Visual Studio Code** | Code editor | Editing, file navigation, the integrated terminal for Ant and Git | your screenshot needed |
| **Git** | Version control | Commits record the development steps; `.gitignore` keeps private data, build output and the coursework PDF out of the repository | `git log`; [development-log.md](development-log.md) |
| **GitHub** | Online hosting of Git repositories | Not used yet: the repository has no remote. Push it yourself when ready | your screenshot needed |
| **Claude Code** (Anthropic), models Claude Opus 5.5 and, for the Admin Console, Claude Opus 5.6 | An AI coding agent working in the terminal and VS Code | Wrote the code, tests, build file and documentation from the project brief, and ran the builds, tests, benchmarks and screenshots, under your direction. See the academic-integrity note below | this repository; the session itself |
| **Agent skills** | Instruction packages for Claude Code | The Superpowers collection is installed in this workspace with only its entry skill, `using-superpowers` (`.claude/skills/`, `skills-lock.json`), which was read at the start. The other Superpowers skills named in the brief (brainstorming, planning, TDD, debugging, code review, verification) are **not installed**, so their practices were followed directly instead of through the skills. The `dataviz` skill bundled with Claude Code guided the chart design | `skills-lock.json` |

### Academic integrity

The specification's "Contract Cheating" clause covers submitting work produced by an
"AI generator service" as one's own. This project was built with Claude Code. Whether and how
to declare that, and what your own contribution and reflection are, is your decision and
your responsibility. Check your module's rules on AI use with your module leader before
submitting.

## Java version decision

- **Development:** JDK 21 (installed LTS).
- **Compilation target:** `release="17"` in `build.xml`. The class files are version 61 (Java 17,
  read from the class-file header), so the jar runs on any Java 17 or newer runtime.
- **Why 17:** it is an older long-term-support version that many lab and student machines still
  have, and it is the newest minimum among the libraries (JUnit 6 requires Java 17; FlatLaf
  needs less). The college
  computers' Java version was not checked; confirm it on the second PC (manual checklist M-01).
- `release` (rather than `source`/`target`) also stops the code from using any Java 18–21
  library method by mistake, because javac checks calls against the Java 17 API.

## Build commands

All commands run from the `Momentum` folder in a terminal (the VS Code terminal works):

| Command | What it does | Result on 29 Dec 2026 |
|---|---|---|
| `ant clean` | Deletes `build/` and `dist/` | BUILD SUCCESSFUL |
| `ant compile` | Compiles `src/` into `build/classes` and copies resources | BUILD SUCCESSFUL |
| `ant run` | Compiles, then starts the app | (22 Dec 2026) Window opened; the process was then stopped |
| `ant test` | Compiles the tests and runs all JUnit tests headless | 161 of 161 passed |
| `ant jar` | Clean build, then `dist/Momentum.jar` with FlatLaf and Inter inside and the licences under `META-INF/licenses` | `dist/Momentum.jar`, about 3.6 MB (3,638,744 bytes) |
| `ant test-report` | Runs the tests and writes `docs/testing/automated-test-results.md` | written |
| `ant ui-test` | Drives the real screens of both workspaces at the same time and writes `docs/testing/ui-walkthrough-results.md` and `admin-ui-walkthrough-results.md` | 27 of 27 and 21 of 21 passed |
| `ant benchmark` | Writes `docs/testing/performance-results.md` | written |
| `ant screenshots` | Renders the screens of both workspaces in light and dark to `docs/screenshots/` | 55 images written |

Start the packaged app with `java -jar dist/Momentum.jar`, or by double-clicking the jar
where Java is associated with `.jar` files.

### Why `ant jar` always builds from clean

javac copies the value of a `static final` constant into every class that uses it. Ant only
recompiles changed source files, so after a constant changes, a class that uses it can keep
the old value. This happened once: after `PasswordUtil.DEFAULT_ITERATIONS` was raised, an
incremental build still hashed new passwords with the old count until `ant clean` was run.
The `jar` target therefore depends on `clean`, so the distributed jar never contains stale
constants.

## Project layout

```
Momentum/
  build.xml          Ant build
  src/momentum/      model, view, controller, util, components, Main.java
  resources/         images (logo), README notes for fonts and icons
  lib/               FlatLaf, Inter (bundled in the jar); lib/test: JUnit (tests only)
  test/              JUnit tests and the report, benchmark, screenshot and walkthrough tools
  data/              user data at run time (git-ignored)
  docs/              this documentation
```

There are no machine-specific paths. The data folder is `data` inside the folder the app is
started from, unless `-Dmomentum.data.dir=<folder>` is given.
