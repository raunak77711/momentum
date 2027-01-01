package momentum.tools;

import static momentum.tools.SwingDriver.byLabel;
import static momentum.tools.SwingDriver.choose;
import static momentum.tools.SwingDriver.click;
import static momentum.tools.SwingDriver.clickNamed;
import static momentum.tools.SwingDriver.find;
import static momentum.tools.SwingDriver.findAll;
import static momentum.tools.SwingDriver.findOrNull;
import static momentum.tools.SwingDriver.later;
import static momentum.tools.SwingDriver.onEdt;
import static momentum.tools.SwingDriver.settle;
import static momentum.tools.SwingDriver.textIn;
import static momentum.tools.SwingDriver.visibleText;
import static momentum.tools.SwingDriver.waitFor;
import static momentum.tools.SwingDriver.waitForDialog;
import static momentum.tools.SwingDriver.waitUntilClosed;

import java.awt.Component;
import java.awt.Graphics2D;
import java.awt.Point;
import java.awt.Toolkit;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import momentum.components.ActivityHeatmapChart;
import momentum.components.StatCard;
import momentum.controller.NavigationController;
import momentum.controller.NavigationController.Page;
import momentum.controller.SettingsController;
import momentum.model.Activity;
import momentum.model.ActivityHeatmap;
import momentum.model.ActivityStatus;
import momentum.model.Goal;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.tools.UiReport.Outcome;
import momentum.util.DateUtil;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.SortUtil.SortField;
import momentum.util.ThemeManager;
import momentum.view.ActivityDetailsPanel;
import momentum.view.ActivityTableModel;
import momentum.view.ActivityView;
import momentum.view.AppShell;
import momentum.view.CategoryView;
import momentum.view.DashboardView;
import momentum.view.GoalView;
import momentum.view.HomeView;
import momentum.view.LoginView;
import momentum.view.MainFrame;
import momentum.view.RecentActivityCard;
import momentum.view.RegisterView;
import momentum.view.SettingsView;

/**
 * Development tool (run with {@code ant ui-test}): drives the real Swing interface the way a
 * user would - typing into the actual forms and pressing the actual buttons - and checks the
 * result both on screen and in the files saved on disk. Every check is recorded as PASS or
 * FAIL in docs/testing/ui-walkthrough-results.md exactly as it happened.
 *
 * <p>It runs on a temporary data folder that is deleted afterwards, so it never touches real
 * user data. What it cannot do is press physical keys or move the real mouse: key shortcuts are
 * invoked through the window's registered key bindings, and buttons through {@code doClick()}.
 */
public final class UiWalkthrough {

    private static final String PASSWORD = "walkthrough1";
    private static final String CREATED_TITLE = "Walkthrough check";
    private static final String EDITED_TITLE = "Walkthrough check (edited)";
    private static final String COURSEWORK_GOAL = "Submit the CS5003NI coursework";

    private final Path dataDir;
    private final UiReport report = new UiReport();
    private MainFrame frame;
    private NavigationController navigation;
    private int createdId = -1;
    private int createdIndex = -1;

    private UiWalkthrough(Path dataDir) {
        this.dataDir = dataDir;
    }

    public static void main(String[] args) throws Exception {
        Path report = Path.of(args.length > 0 ? args[0] : "docs/testing/ui-walkthrough-results.md");
        Path data = Files.createTempDirectory("momentum-ui-walkthrough");
        UiWalkthrough walkthrough = new UiWalkthrough(data);
        try {
            walkthrough.runAll();
        } finally {
            UiReport.closeAllWindows();
            UiReport.deleteRecursively(data);
        }
        System.exit(walkthrough.report.finish(report, "UI walkthrough results", "UiWalkthrough", ""));
    }

    // ================================================================ the walkthrough

    private void runAll() throws Exception {
        start();
        report.check("UI-01", "Registration rejects a password confirmation that does not match",
                "Name \"Sam Rai\", username \"sam\", password \"" + PASSWORD + "\", confirmation \"walkthrough2\"",
                "Message \"Passwords do not match.\"; no account saved; registration form still open",
                this::registrationMismatch);
        report.check("UI-02", "Registration with valid details signs the new user in",
                "Same details with a matching confirmation",
                "Home screen greets Sam; one account saved with a salt and PBKDF2 hash; the password text "
                        + "appears in no saved file",
                this::registrationSuccess);
        report.check("UI-03", "Demonstration records are created once for a new account",
                "First sign-in of \"sam\"",
                "10 activities marked Sample, 6 categories, 2 goals saved; Dashboard total shows 10",
                this::sampleData);
        report.check("UI-04", "Create an activity through the New activity form",
                "Title \"" + CREATED_TITLE + "\", duration 45, status Completed, today's date",
                "Saved with a new unique ID; table shows 11 activities; Dashboard total 11 and completed 8",
                this::createActivity);
        report.check("UI-05", "The form rejects an invalid duration (NumberFormatException path)",
                "Duration \"abc\", then \"-5\"",
                "Specific duration messages under the field; dialog stays open; nothing saved",
                this::invalidDuration);
        report.check("UI-06", "The form rejects an impossible date and a future completed activity",
                "Date \"2026-02-30\"; then today + 3 days with status Completed",
                "\"...is not a real calendar date...\" then \"A completed activity cannot be dated in the "
                        + "future...\"; nothing saved",
                this::invalidDates);
        report.check("UI-07", "Edit an activity through the details panel",
                "Select the new record, Edit, title \"" + EDITED_TITLE + "\", duration 50",
                "Same ID and list position; new title and duration saved",
                this::editActivity);
        report.check("UI-08", "Delete asks for confirmation; Cancel keeps the record, Delete removes it",
                "Delete, Cancel; then Delete, Delete",
                "Record kept after Cancel; removed after confirming; Dashboard total back to 10",
                this::deleteActivity);
        report.check("UI-09", "Undo restores a deleted activity with its ID and position",
                "Undo button on the Activities screen",
                "Record back with the same ID, edited title and original list position; 11 activities",
                this::undoDelete);
        report.check("UI-10", "Repeated undo reverses the update and then the creation",
                "Undo twice more",
                "Title back to \"" + CREATED_TITLE + "\" (45 min), then the record is gone; Undo disabled; "
                        + "saved recent queue holds 5 records without it; Dashboard total 10, completed 7",
                this::repeatedUndo);
        report.check("UI-11", "Home screen tick-off updates today's figures, and undo reverts it",
                "Tick the first unfinished activity in Today's activities, then Undo",
                "Saved status Completed and \"Completed today\" + 1; after Undo the original status is back",
                this::homeTick);
        report.check("UI-12", "Exact search uses binary search and returns every duplicate title",
                "Mode \"Exact match\", text \"morning run\"",
                "Every stored record titled \"morning run\" (any case) and nothing else; caption names "
                        + "binary search",
                this::binarySearch);
        report.check("UI-13", "Contains search uses linear search over title, description and date",
                "Mode \"Contains\", text \"run\"",
                "Exactly the stored records whose title, description or date contains \"run\"",
                this::linearSearch);
        report.check("UI-14", "Sorting by duration works in both directions",
                "Sort by \"Duration\", then the direction button",
                "Table durations in order one way, then exactly reversed order the other way",
                this::sortByDuration);
        report.check("UI-15", "Duplicate category names are rejected after trimming and ignoring case",
                "New category \" fitness \", then \"Music practice\"",
                "\"A category with this name already exists.\"; then \"Music practice\" saved (7 categories)",
                this::duplicateCategory);
        report.check("UI-16", "Milestones: add, move and complete update the goal progress",
                "Goal \"" + COURSEWORK_GOAL + "\" (2 of 5 done): add \"Final proofread\", move it up, mark it done",
                "Progress 40% -> 33% (2/6) -> still 33% at position 5 -> 50% (3/6); order saved",
                this::milestones);
        report.check("UI-17", "Keyboard navigation between the main screens",
                "Ctrl+1 ... Ctrl+5 and Ctrl+, (invoked through the window's key bindings)",
                "Home, Dashboard, Activities, Goals, Categories and Settings shown in turn",
                this::keyboardNavigation);
        report.check("UI-18", "The layout adapts when the window is resized",
                "Window 1440 x 900, then the minimum 1024 x 680",
                "Dashboard tiles in 4 columns, then 2; Activities details panel shown, then hidden",
                this::resizing);
        report.check("UI-19", "Theme switch rebuilds the screens and keeps the data",
                "Settings > Theme: Dark, then Light",
                "Dark theme active, Settings still open and setting saved; Light restored; Dashboard total "
                        + "still 10",
                this::themeSwitch);
        report.check("UI-20", "Sign-in rejects a wrong password",
                "Log out, then username \"sam\" with password \"wrongpass1\"",
                "\"Incorrect username or password.\"; still on the sign-in screen",
                this::wrongPassword);
        report.check("UI-21", "Log out and sign back in",
                "Username \"sam\", password \"" + PASSWORD + "\"",
                "Signed in again; the new category and milestone are still there",
                this::signBackIn);
        report.check("UI-22", "Each account only sees its own records",
                "Log out; register \"Lee Gurung\" (\"lee\")",
                "Lee gets their own 10 sample records and 6 categories, without Sam's \"Music practice\"; "
                        + "Sam's saved data unchanged",
                this::userIsolation);
        report.check("UI-23", "Data survives closing and reopening the application",
                "Close the window; start a new window on the same data folder; sign in as \"sam\"",
                "Sign-in form remembers the last user; Sam's 10 activities, 7 categories and 6 milestones are "
                        + "loaded; sample records not added again",
                this::restartPersistence);
        report.check("UI-24", "Home carousel shows the recent-activity Queue and pages through it",
                "Home screen at 1440 x 900; press Next, then Previous",
                "Cards in the saved queue's newest-first order; \"1\u20134 of 5\" -> \"2\u20135 of 5\" (Next disabled) "
                        + "-> \"1\u20134 of 5\"",
                this::recentCarousel);
        report.check("UI-25", "Every page opens scrolled to the top",
                "After the restart in UI-23, open Home, Dashboard, Activities, Goals, Categories and Settings "
                        + "for the first time",
                "Every visible scroll area of every page starts at position 0 (nothing scrolls a page by itself)",
                this::pagesOpenAtTop);
        report.check("UI-26", "Activity heatmap shows the saved completions and opens a day in Activities",
                "Dashboard after UI-25: read the heatmap figures; point at the square of the latest day with a "
                        + "completed activity; click it",
                "Total equals the completed records saved for the last 53 weeks; the square's tooltip gives that "
                        + "day's count; the click opens Activities with an exact (binary) date search for the day, "
                        + "status Completed, listing the same number of records",
                this::heatmapDay);
        report.check("UI-27", "The line that names the algorithms is readable",
                "Exact match \"morning run\" at 1440 x 900, then at the minimum 1024 x 680",
                "Whole text visible at 1440 x 900; when space is short only the end is cut off, so the line still "
                        + "starts with \"Binary search\"",
                this::algorithmLineReadable);
    }

    // ================================================================ checks

    private Outcome registrationMismatch() throws Exception {
        onEdt(() -> click(frame, "Create an account"));
        settle();
        onEdt(() -> {
            RegisterView form = find(frame, RegisterView.class, Component::isShowing);
            byLabel(form, JTextField.class, "Your name").setText("Sam Rai");
            byLabel(form, JTextField.class, "Username").setText("sam");
            byLabel(form, JPasswordField.class, "Password").setText(PASSWORD);
            byLabel(form, JPasswordField.class, "Confirm password").setText("walkthrough2");
            click(form, "Create account");
        });
        waitFor("the mismatch message", () -> textIn(frame).contains("Passwords do not match."), 10_000);
        int accounts = loadUsers().size();
        boolean formOpen = onEdt(() -> findOrNull(frame, RegisterView.class, Component::isShowing) != null);
        return new Outcome(accounts == 0 && formOpen, "Message \"Passwords do not match.\" shown; accounts saved: "
                + accounts + "; registration form " + (formOpen ? "still open" : "closed"));
    }

    private Outcome registrationSuccess() throws Exception {
        onEdt(() -> {
            RegisterView form = find(frame, RegisterView.class, Component::isShowing);
            byLabel(form, JPasswordField.class, "Confirm password").setText(PASSWORD);
            click(form, "Create account");
        });
        waitForShell();
        boolean home = isShowing(HomeView.class);
        boolean greets = visibleText(frame).contains("Sam");
        List<User> users = loadUsers();
        User user = users.isEmpty() ? null : users.get(0);
        boolean hashed = user != null && !user.getSalt().isEmpty() && !user.getPasswordHash().equals(PASSWORD)
                && user.getIterations() > 0;
        boolean plaintextFound = anyFileContains(dataDir, PASSWORD);
        return new Outcome(home && greets && users.size() == 1 && hashed && !plaintextFound,
                "Home " + (home ? "shown" : "not shown") + ", greeting " + (greets ? "includes" : "lacks")
                        + " \"Sam\"; accounts saved: " + users.size()
                        + (user == null ? "" : "; PBKDF2 iterations " + user.getIterations()
                        + ", salt " + user.getSalt().length() + " chars")
                        + "; password text found in files: " + (plaintextFound ? "yes" : "no"));
    }

    private Outcome sampleData() throws Exception {
        Workspace saved = disk("sam");
        long samples = saved.getActivities().stream().filter(Activity::isSample).count();
        go(Page.DASHBOARD);
        String total = stat("Total activities");
        boolean pass = saved.getActivityCount() == 10 && samples == 10 && saved.getCategories().size() == 6
                && saved.getGoals().size() == 2 && saved.isSampleDataSeeded() && "10".equals(total);
        return new Outcome(pass, saved.getActivityCount() + " activities (" + samples + " Sample), "
                + saved.getCategories().size() + " categories, " + saved.getGoals().size()
                + " goals saved; seeded flag " + saved.isSampleDataSeeded() + "; Dashboard total " + total);
    }

    private Outcome createActivity() throws Exception {
        go(Page.ACTIVITIES);
        later(() -> click(frame, "New activity"));
        JDialog dialog = waitForDialog("New activity");
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Title").setText(CREATED_TITLE);
            byLabel(dialog, JTextField.class, "Duration").setText("45");
            choose(dialog, "Completed");
            click(dialog, "Add activity");
        });
        waitUntilClosed(dialog);
        settle(300);
        Workspace saved = disk("sam");
        Activity created = findByTitle(saved, CREATED_TITLE);
        Set<Integer> ids = new HashSet<>();
        saved.getActivities().forEach(a -> ids.add(a.getId()));
        String listText = visibleText(view(ActivityView.class));
        boolean listed = listText.contains("Showing all 11 activities");
        go(Page.DASHBOARD);
        String total = stat("Total activities");
        String completed = stat("Completed");
        if (created != null) {
            createdId = created.getId();
        }
        boolean pass = created != null && saved.getActivityCount() == 11 && ids.size() == 11
                && created.getDurationMinutes() == 45 && created.getStatus() == ActivityStatus.COMPLETED
                && created.getDate().equals(LocalDate.now()) && !created.isSample() && listed
                && "11".equals(total) && "8".equals(completed);
        return new Outcome(pass, created == null ? "Record not found in the saved file"
                : "Saved as ID " + created.getId() + " (" + created.getDurationMinutes() + " min, "
                + created.getStatus().getLabel() + ", " + created.getDate() + "); " + ids.size()
                + " distinct IDs; list " + (listed ? "shows" : "does not show") + " \"Showing all 11 activities\"; "
                + "Dashboard total " + total + ", completed " + completed);
    }

    private Outcome invalidDuration() throws Exception {
        go(Page.ACTIVITIES);
        later(() -> click(frame, "New activity"));
        JDialog dialog = waitForDialog("New activity");
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Title").setText("Invalid duration test");
            byLabel(dialog, JTextField.class, "Duration").setText("abc");
            click(dialog, "Add activity");
        });
        settle(300);
        String first = visibleText(dialog);
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Duration").setText("-5");
            click(dialog, "Add activity");
        });
        settle(300);
        String second = visibleText(dialog);
        boolean open = onEdt(dialog::isShowing);
        onEdt(() -> click(dialog, "Cancel"));
        waitUntilClosed(dialog);
        boolean textMessage = first.contains("Duration must be a valid non-negative whole number of minutes");
        boolean negativeMessage = second.contains("Negative values are not allowed.");
        int count = disk("sam").getActivityCount();
        return new Outcome(textMessage && negativeMessage && open && count == 11,
                "\"abc\": " + (textMessage ? "\"Duration must be a valid non-negative whole number of minutes, "
                        + "for example 45.\"" : "expected message missing") + "; \"-5\": "
                        + (negativeMessage ? "\"...Negative values are not allowed.\"" : "expected message missing")
                        + "; dialog " + (open ? "stayed open" : "closed") + "; saved activities: " + count);
    }

    private Outcome invalidDates() throws Exception {
        later(() -> click(frame, "New activity"));
        JDialog dialog = waitForDialog("New activity");
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Title").setText("Invalid date test");
            byLabel(dialog, JTextField.class, "Date").setText("2026-02-30");
            click(dialog, "Add activity");
        });
        settle(300);
        String first = visibleText(dialog);
        String future = LocalDate.now().plusDays(3).toString();
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Date").setText(future);
            choose(dialog, "Completed");
            click(dialog, "Add activity");
        });
        settle(300);
        String second = visibleText(dialog);
        onEdt(() -> click(dialog, "Cancel"));
        waitUntilClosed(dialog);
        boolean impossible = first.contains("2026-02-30 is not a real calendar date");
        boolean futureCompleted = second.contains("A completed activity cannot be dated in the future");
        int count = disk("sam").getActivityCount();
        return new Outcome(impossible && futureCompleted && count == 11,
                "\"2026-02-30\": " + (impossible ? "\"2026-02-30 is not a real calendar date (that month does not "
                        + "have day 30)...\"" : "expected message missing") + "; " + future + " + Completed: "
                        + (futureCompleted ? "\"A completed activity cannot be dated in the future...\""
                        : "expected message missing") + "; saved activities: " + count);
    }

    private Outcome editActivity() throws Exception {
        requireCreated();
        createdIndex = disk("sam").indexOfActivity(createdId);
        go(Page.ACTIVITIES);
        onEdt(() -> showing(ActivityView.class).select(createdId));
        settle();
        later(() -> click(detailsPanel(), "Edit"));
        JDialog dialog = waitForDialog("Edit activity");
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Title").setText(EDITED_TITLE);
            byLabel(dialog, JTextField.class, "Duration").setText("50");
            click(dialog, "Save changes");
        });
        waitUntilClosed(dialog);
        Workspace saved = disk("sam");
        Activity edited = saved.findActivity(createdId);
        int index = saved.indexOfActivity(createdId);
        boolean pass = edited != null && EDITED_TITLE.equals(edited.getTitle()) && edited.getDurationMinutes() == 50
                && index == createdIndex && saved.getActivityCount() == 11;
        return new Outcome(pass, edited == null ? "Record missing after the edit"
                : "ID " + edited.getId() + " now \"" + edited.getTitle() + "\", " + edited.getDurationMinutes()
                + " min; list position " + index + " (was " + createdIndex + "); " + saved.getActivityCount()
                + " activities");
    }

    private Outcome deleteActivity() throws Exception {
        requireCreated();
        onEdt(() -> showing(ActivityView.class).select(createdId));
        settle();
        later(() -> click(detailsPanel(), "Delete"));
        JDialog confirm = waitForDialog("Delete activity?");
        onEdt(() -> click(confirm, "Cancel"));
        waitUntilClosed(confirm);
        boolean keptAfterCancel = disk("sam").findActivity(createdId) != null;

        onEdt(() -> showing(ActivityView.class).select(createdId));
        settle();
        later(() -> click(detailsPanel(), "Delete"));
        JDialog confirmAgain = waitForDialog("Delete activity?");
        onEdt(() -> click(confirmAgain, "Delete"));
        waitUntilClosed(confirmAgain);
        Workspace saved = disk("sam");
        boolean removed = saved.findActivity(createdId) == null;
        go(Page.DASHBOARD);
        String total = stat("Total activities");
        return new Outcome(keptAfterCancel && removed && saved.getActivityCount() == 10 && "10".equals(total),
                "After Cancel: " + (keptAfterCancel ? "kept" : "missing") + "; after Delete: "
                        + (removed ? "removed" : "still saved") + ", " + saved.getActivityCount()
                        + " activities saved; Dashboard total " + total);
    }

    private Outcome undoDelete() throws Exception {
        go(Page.ACTIVITIES);
        onEdt(() -> click(showing(ActivityView.class), "Undo"));
        settle(300);
        Workspace saved = disk("sam");
        Activity restored = saved.findActivity(createdId);
        int index = saved.indexOfActivity(createdId);
        boolean pass = restored != null && EDITED_TITLE.equals(restored.getTitle()) && index == createdIndex
                && saved.getActivityCount() == 11;
        return new Outcome(pass, restored == null ? "Record not restored"
                : "ID " + restored.getId() + " restored as \"" + restored.getTitle() + "\" at position " + index
                + " (was " + createdIndex + "); " + saved.getActivityCount() + " activities");
    }

    private Outcome repeatedUndo() throws Exception {
        ActivityView activities = view(ActivityView.class);
        onEdt(() -> click(activities, "Undo"));
        settle(300);
        Activity reverted = disk("sam").findActivity(createdId);
        boolean updateUndone = reverted != null && CREATED_TITLE.equals(reverted.getTitle())
                && reverted.getDurationMinutes() == 45;

        onEdt(() -> click(activities, "Undo"));
        settle(300);
        Workspace saved = disk("sam");
        boolean createUndone = saved.findActivity(createdId) == null && saved.getActivityCount() == 10;
        boolean undoDisabled = onEdt(() -> !find(activities, JButton.class,
                b -> "Undo".equals(b.getText()) && b.isShowing()).isEnabled());
        List<Activity> recent = saved.getRecentActivities().newestFirst();
        boolean queueClean = recent.size() == 5 && recent.stream().noneMatch(a -> a.getId() == createdId);
        go(Page.DASHBOARD);
        String total = stat("Total activities");
        String completed = stat("Completed");
        boolean pass = updateUndone && createUndone && undoDisabled && queueClean && "10".equals(total)
                && "7".equals(completed);
        return new Outcome(pass, "First undo: " + (reverted == null ? "record missing"
                : "\"" + reverted.getTitle() + "\", " + reverted.getDurationMinutes() + " min")
                + "; second undo: " + (createUndone ? "record removed" : "record still saved")
                + "; Undo " + (undoDisabled ? "disabled" : "still enabled") + "; saved recent queue: "
                + recent.size() + " records" + (queueClean ? ", created record absent" : ", contains created record")
                + "; Dashboard total " + total + ", completed " + completed);
    }

    private Outcome homeTick() throws Exception {
        go(Page.HOME);
        JButton tick = onEdt(() -> findOrNull(showing(HomeView.class), JButton.class, b -> b.isShowing()
                && b.getAccessibleContext().getAccessibleName() != null
                && b.getAccessibleContext().getAccessibleName().startsWith("Mark completed: ")));
        if (tick == null) {
            return new Outcome(false, "No unfinished activity is dated today in the sample data, so there was "
                    + "nothing to tick");
        }
        String title = onEdt(() -> tick.getAccessibleContext().getAccessibleName()).substring("Mark completed: ".length());
        Activity before = findByTitle(disk("sam"), title);
        String completedBefore = stat("Completed today");
        onEdt(() -> tick.doClick());
        settle(300);
        Activity after = disk("sam").findActivity(before.getId());
        String completedAfter = stat("Completed today");
        go(Page.ACTIVITIES);
        onEdt(() -> click(showing(ActivityView.class), "Undo"));
        settle(300);
        Activity undone = disk("sam").findActivity(before.getId());
        boolean pass = after.getStatus() == ActivityStatus.COMPLETED
                && Integer.parseInt(completedAfter) == Integer.parseInt(completedBefore) + 1
                && undone.getStatus() == before.getStatus();
        return new Outcome(pass, "\"" + title + "\": " + before.getStatus().getLabel() + " -> "
                + after.getStatus().getLabel() + " -> after Undo " + undone.getStatus().getLabel()
                + "; \"Completed today\" " + completedBefore + " -> " + completedAfter);
    }

    private Outcome binarySearch() throws Exception {
        go(Page.ACTIVITIES);
        ActivityView view = view(ActivityView.class);
        onEdt(() -> {
            choose(view, "Exact match");
            searchField(view).setText("morning run");
        });
        settle(500);
        List<Activity> shown = tableRows(view);
        String caption = algorithmCaption(view);
        int expected = 0;
        for (Activity activity : disk("sam").getActivities()) {
            if (activity.getTitle().equalsIgnoreCase("morning run")) {
                expected++;
            }
        }
        boolean allMatch = shown.stream().allMatch(a -> a.getTitle().equalsIgnoreCase("morning run"));
        boolean pass = expected >= 2 && shown.size() == expected && allMatch
                && caption.toLowerCase().contains("binary search");
        return new Outcome(pass, shown.size() + " rows shown (" + expected + " stored records have that title), "
                + (allMatch ? "all" : "not all") + " exact matches; caption: \"" + caption + "\"");
    }

    private Outcome linearSearch() throws Exception {
        ActivityView view = view(ActivityView.class);
        onEdt(() -> {
            choose(view, "Contains");
            searchField(view).setText("run");
        });
        settle(500);
        List<Activity> shown = tableRows(view);
        String caption = algorithmCaption(view);
        Set<Integer> expected = new TreeSet<>();
        for (Activity activity : disk("sam").getActivities()) {
            if (activity.getTitle().toLowerCase().contains("run")
                    || activity.getDescription().toLowerCase().contains("run")
                    || activity.getDate().toString().contains("run")) {
                expected.add(activity.getId());
            }
        }
        Set<Integer> actual = new TreeSet<>();
        shown.forEach(a -> actual.add(a.getId()));
        onEdt(() -> searchField(view).setText(""));
        settle(400);
        boolean pass = actual.equals(expected) && caption.toLowerCase().contains("linear search");
        return new Outcome(pass, "Rows shown: IDs " + actual + "; expected IDs " + expected + "; caption: \""
                + caption + "\"");
    }

    private Outcome sortByDuration() throws Exception {
        ActivityView view = view(ActivityView.class);
        onEdt(() -> sortBox(view).setSelectedItem(SortField.DURATION));
        settle(300);
        String firstDirection = directionText(view);
        List<Integer> first = durations(tableRows(view));
        onEdt(() -> click(view, firstDirection));
        settle(300);
        String secondDirection = directionText(view);
        List<Integer> second = durations(tableRows(view));
        onEdt(() -> sortBox(view).setSelectedItem(SortField.DATE));
        settle(300);
        boolean firstAscending = firstDirection.equals("Shortest first");
        boolean firstOrdered = isOrdered(first, firstAscending);
        boolean secondOrdered = isOrdered(second, !firstAscending);
        List<Integer> reversed = new ArrayList<>(first);
        java.util.Collections.reverse(reversed); // only used to compare the two orders in this check
        boolean pass = first.size() == 10 && firstOrdered && secondOrdered && reversed.equals(second);
        return new Outcome(pass, "\"" + firstDirection + "\": " + first + "; \"" + secondDirection + "\": " + second);
    }

    private Outcome duplicateCategory() throws Exception {
        go(Page.CATEGORIES);
        later(() -> click(frame, "New category"));
        JDialog dialog = waitForDialog("New category");
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Category name").setText(" fitness ");
            click(dialog, "Create");
        });
        settle(300);
        String message = visibleText(dialog);
        boolean rejected = message.contains("A category with this name already exists.");
        boolean stillOpen = onEdt(dialog::isShowing);
        int countAfterDuplicate = disk("sam").getCategories().size();
        onEdt(() -> {
            byLabel(dialog, JTextField.class, "Category name").setText("Music practice");
            click(dialog, "Create");
        });
        waitUntilClosed(dialog);
        Workspace saved = disk("sam");
        boolean added = saved.findCategoryByName("music practice") != null;
        boolean listed = visibleText(view(CategoryView.class)).contains("Music practice")
                || tableContains(view(CategoryView.class), "Music practice");
        boolean pass = rejected && stillOpen && countAfterDuplicate == 6 && added && listed
                && saved.getCategories().size() == 7;
        return new Outcome(pass, "\" fitness \": " + (rejected ? "\"A category with this name already exists.\""
                : "not rejected") + ", dialog " + (stillOpen ? "stayed open" : "closed") + ", categories saved: "
                + countAfterDuplicate + "; \"Music practice\": " + (added ? "saved" : "not saved") + ", "
                + (listed ? "listed" : "not listed") + "; categories saved: " + saved.getCategories().size());
    }

    private Outcome milestones() throws Exception {
        go(Page.GOALS);
        GoalView view = view(GoalView.class);
        Goal goal = findGoal(disk("sam"), COURSEWORK_GOAL);
        onEdt(() -> {
            @SuppressWarnings("unchecked")
            JList<Goal> goals = find(view, JList.class, l -> "Goals".equals(l.getAccessibleContext().getAccessibleName()));
            for (int i = 0; i < goals.getModel().getSize(); i++) {
                if (goals.getModel().getElementAt(i).getId() == goal.getId()) {
                    goals.setSelectedIndex(i);
                }
            }
            milestoneList(view).clearSelection();
        });
        settle();
        int start = goal.getProgressPercent();

        later(() -> click(view, "Add"));
        JDialog dialog = waitForDialog("Add milestone");
        onEdt(() -> {
            find(dialog, JTextField.class, Component::isShowing).setText("Final proofread");
            click(dialog, "Add");
        });
        waitUntilClosed(dialog);
        Goal afterAdd = findGoal(disk("sam"), COURSEWORK_GOAL);
        int addedIndex = indexOfMilestone(afterAdd, "Final proofread");

        onEdt(() -> milestoneList(view).setSelectedIndex(addedIndex));
        onEdt(() -> clickNamed(view, "Move up (Alt+Up)"));
        settle();
        Goal afterMove = findGoal(disk("sam"), COURSEWORK_GOAL);
        int movedIndex = indexOfMilestone(afterMove, "Final proofread");

        onEdt(() -> milestoneList(view).setSelectedIndex(movedIndex));
        onEdt(() -> clickNamed(view, "Mark done / not done (Space)"));
        settle();
        Goal afterDone = findGoal(disk("sam"), COURSEWORK_GOAL);
        boolean shown = visibleText(view).contains("50%");

        boolean pass = start == 40 && afterAdd.getMilestoneCount() == 6 && addedIndex == 5
                && afterAdd.getProgressPercent() == 33 && movedIndex == 4 && afterMove.getProgressPercent() == 33
                && afterDone.getProgressPercent() == 50 && shown;
        return new Outcome(pass, "Start " + start + "%; after add: " + afterAdd.getMilestoneCount()
                + " milestones, new one at index " + addedIndex + ", " + afterAdd.getProgressPercent()
                + "%; after move up: index " + movedIndex + ", " + afterMove.getProgressPercent()
                + "%; after marking done: " + afterDone.getProgressPercent() + "% saved, "
                + (shown ? "50% shown on screen" : "50% not shown on screen"));
    }

    private Outcome keyboardNavigation() throws Exception {
        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        int[] keys = {KeyEvent.VK_1, KeyEvent.VK_2, KeyEvent.VK_3, KeyEvent.VK_4, KeyEvent.VK_5, KeyEvent.VK_COMMA};
        List<Class<? extends Component>> screens = List.of(HomeView.class, DashboardView.class, ActivityView.class,
                GoalView.class, CategoryView.class, SettingsView.class);
        String[] names = {"Ctrl+1", "Ctrl+2", "Ctrl+3", "Ctrl+4", "Ctrl+5", "Ctrl+,"};
        StringBuilder actual = new StringBuilder();
        boolean pass = true;
        for (int i = 0; i < keys.length; i++) {
            KeyStroke stroke = KeyStroke.getKeyStroke(keys[i], menuKey);
            onEdt(() -> {
                AppShell shell = (AppShell) frame.getContentPane();
                Object name = shell.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(stroke);
                Action action = name == null ? null : shell.getActionMap().get(name);
                if (action == null) {
                    throw new IllegalStateException("No key binding for " + stroke);
                }
                action.actionPerformed(new ActionEvent(shell, ActionEvent.ACTION_PERFORMED, name.toString()));
            });
            settle(150);
            boolean showing = isShowing(screens.get(i));
            pass &= showing;
            actual.append(names[i]).append(" -> ").append(showing ? screens.get(i).getSimpleName() : "wrong screen");
            if (i < keys.length - 1) {
                actual.append(", ");
            }
        }
        return new Outcome(pass, actual.toString());
    }

    private Outcome resizing() throws Exception {
        go(Page.DASHBOARD);
        int wideColumns = dashboardColumns();
        go(Page.ACTIVITIES);
        boolean wideDetails = isShowing(ActivityDetailsPanel.class);
        onEdt(() -> frame.setSize(MainFrame.MINIMUM_SIZE));
        settle(400);
        go(Page.DASHBOARD);
        settle(300);
        int narrowColumns = dashboardColumns();
        go(Page.ACTIVITIES);
        settle(300);
        boolean narrowDetails = isShowing(ActivityDetailsPanel.class);
        onEdt(() -> frame.setSize(1440, 900));
        settle(400);
        boolean pass = wideColumns == 4 && narrowColumns == 2 && wideDetails && !narrowDetails;
        return new Outcome(pass, "1440 x 900: " + wideColumns + " tile columns, details panel "
                + (wideDetails ? "shown" : "hidden") + "; 1024 x 680: " + narrowColumns + " tile columns, details panel "
                + (narrowDetails ? "shown" : "hidden"));
    }

    private Outcome themeSwitch() throws Exception {
        go(Page.SETTINGS);
        onEdt(() -> choose(frame, "Dark"));
        settle(600);
        boolean dark = onEdt(ThemeManager::isDark);
        boolean settingsOpen = isShowing(SettingsView.class);
        boolean saved = new SettingsController(new FileHandler(dataDir)).isDarkTheme();
        onEdt(() -> choose(frame, "Light"));
        settle(600);
        boolean light = !onEdt(ThemeManager::isDark);
        go(Page.DASHBOARD);
        String total = stat("Total activities");
        boolean pass = dark && settingsOpen && saved && light && "10".equals(total);
        return new Outcome(pass, "After Dark: dark theme " + (dark ? "active" : "not active") + ", Settings "
                + (settingsOpen ? "still open" : "not open") + ", saved setting dark=" + saved + "; after Light: "
                + (light ? "light theme active" : "still dark") + "; Dashboard total " + total);
    }

    private Outcome wrongPassword() throws Exception {
        go(Page.SETTINGS);
        onEdt(() -> click(frame, "Log out"));
        waitFor("the sign-in screen", () -> findOrNull(frame, LoginView.class, Component::isShowing) != null, 10_000);
        settle();
        onEdt(() -> {
            LoginView login = find(frame, LoginView.class, Component::isShowing);
            byLabel(login, JTextField.class, "Username").setText("sam");
            byLabel(login, JPasswordField.class, "Password").setText("wrongpass1");
            click(login, "Sign in");
        });
        waitFor("the sign-in error", () -> textIn(frame).contains("Incorrect username or password."), 15_000);
        boolean stillLogin = onEdt(() -> !(frame.getContentPane() instanceof AppShell));
        return new Outcome(stillLogin, "\"Incorrect username or password.\" shown; "
                + (stillLogin ? "still on the sign-in screen" : "signed in"));
    }

    private Outcome signBackIn() throws Exception {
        signIn("sam");
        Workspace saved = disk("sam");
        Goal goal = findGoal(saved, COURSEWORK_GOAL);
        go(Page.CATEGORIES);
        boolean listed = tableContains(view(CategoryView.class), "Music practice");
        boolean pass = listed && goal.getMilestoneCount() == 6 && saved.getActivityCount() == 10;
        return new Outcome(pass, "Signed in; \"Music practice\" " + (listed ? "listed" : "missing") + "; goal has "
                + goal.getMilestoneCount() + " milestones; " + saved.getActivityCount() + " activities");
    }

    private Outcome userIsolation() throws Exception {
        go(Page.SETTINGS);
        onEdt(() -> click(frame, "Log out"));
        waitFor("the sign-in screen", () -> findOrNull(frame, LoginView.class, Component::isShowing) != null, 10_000);
        settle();
        onEdt(() -> click(frame, "Create an account"));
        settle();
        onEdt(() -> {
            RegisterView form = find(frame, RegisterView.class, Component::isShowing);
            byLabel(form, JTextField.class, "Your name").setText("Lee Gurung");
            byLabel(form, JTextField.class, "Username").setText("lee");
            byLabel(form, JPasswordField.class, "Password").setText("leepass2026");
            byLabel(form, JPasswordField.class, "Confirm password").setText("leepass2026");
            click(form, "Create account");
        });
        waitForShell();
        go(Page.CATEGORIES);
        boolean seesOther = tableContains(view(CategoryView.class), "Music practice");
        Workspace lee = disk("lee");
        Workspace sam = disk("sam");
        boolean separateFolders = !new FileHandler(dataDir).getUserDir("lee")
                .equals(new FileHandler(dataDir).getUserDir("sam"));
        boolean pass = !seesOther && lee.getActivityCount() == 10 && lee.getCategories().size() == 6
                && lee.findCategoryByName("Music practice") == null && sam.getCategories().size() == 7
                && sam.getActivityCount() == 10 && separateFolders;
        go(Page.SETTINGS);
        onEdt(() -> click(frame, "Log out"));
        settle();
        return new Outcome(pass, "Lee: " + lee.getActivityCount() + " activities, " + lee.getCategories().size()
                + " categories, \"Music practice\" " + (seesOther ? "visible" : "not visible") + "; Sam (saved): "
                + sam.getActivityCount() + " activities, " + sam.getCategories().size() + " categories; "
                + (separateFolders ? "separate data folders" : "shared folder"));
    }

    private Outcome restartPersistence() throws Exception {
        onEdt(() -> frame.dispose());
        settle();
        start();
        String remembered = onEdt(() -> byLabel(find(frame, LoginView.class, Component::isShowing), JTextField.class,
                "Username").getText());
        signIn("sam");
        go(Page.ACTIVITIES);
        boolean listed = visibleText(view(ActivityView.class)).contains("Showing all 10 activities");
        go(Page.CATEGORIES);
        boolean category = tableContains(view(CategoryView.class), "Music practice");
        Workspace saved = disk("sam");
        Goal goal = findGoal(saved, COURSEWORK_GOAL);
        long samples = saved.getActivities().stream().filter(Activity::isSample).count();
        boolean pass = "lee".equals(remembered) && listed && category && goal.getMilestoneCount() == 6
                && goal.getProgressPercent() == 50 && saved.getActivityCount() == 10 && samples == 10;
        return new Outcome(pass, "Username field pre-filled with \"" + remembered + "\"; Activities "
                + (listed ? "shows" : "does not show") + " \"Showing all 10 activities\"; \"Music practice\" "
                + (category ? "listed" : "missing") + "; goal " + goal.getMilestoneCount() + " milestones, "
                + goal.getProgressPercent() + "%; " + samples + " Sample records (not duplicated)");
    }

    private Outcome recentCarousel() throws Exception {
        go(Page.HOME);
        List<String> queue = new ArrayList<>();
        disk("sam").getRecentActivities().newestFirst().forEach(a -> queue.add(a.getTitle()));
        HomeView home = view(HomeView.class);
        String start = carouselState(home);
        boolean startOk = start.equals(expectedCarousel(queue, 0, 4));
        onEdt(() -> clickNamed(home, "Next"));
        settle();
        String afterNext = carouselState(home);
        boolean nextDisabled = onEdt(() -> !find(home, JButton.class, b -> b.isShowing()
                && "Next".equals(b.getAccessibleContext().getAccessibleName())).isEnabled());
        boolean nextOk = afterNext.equals(expectedCarousel(queue, 1, 4));
        onEdt(() -> clickNamed(home, "Previous"));
        settle();
        String afterPrevious = carouselState(home);
        boolean pass = queue.size() == 5 && startOk && nextOk && nextDisabled
                && afterPrevious.equals(expectedCarousel(queue, 0, 4));
        return new Outcome(pass, "Start: " + start + "; after Next: " + afterNext + " (Next "
                + (nextDisabled ? "disabled" : "enabled") + "); after Previous: " + afterPrevious);
    }

    /** "position label: title, title, ..." for the cards the carousel currently shows, left to right. */
    private static String carouselState(HomeView home) throws Exception {
        return onEdt(() -> {
            List<RecentActivityCard> cards = new ArrayList<>(findAll(home, RecentActivityCard.class,
                    Component::isShowing));
            cards.sort(Comparator.comparingInt(Component::getX)); // order on screen, only for this check
            StringBuilder text = new StringBuilder();
            for (javax.swing.JLabel label : findAll(home, javax.swing.JLabel.class, Component::isShowing)) {
                if (label.getText() != null && label.getText().matches("\\d+\u2013\\d+ of \\d+")) {
                    text.append(label.getText());
                }
            }
            text.append(":");
            for (RecentActivityCard card : cards) {
                String name = card.getAccessibleContext().getAccessibleName();
                text.append(' ').append(name.substring(0, name.indexOf(", ")));
            }
            return text.toString();
        });
    }

    private static String expectedCarousel(List<String> queue, int first, int count) {
        StringBuilder text = new StringBuilder();
        text.append(first + 1).append('\u2013').append(Math.min(queue.size(), first + count)).append(" of ")
                .append(queue.size()).append(':');
        for (int i = first; i < Math.min(queue.size(), first + count); i++) {
            text.append(' ').append(queue.get(i));
        }
        return text.toString();
    }

    private Outcome pagesOpenAtTop() throws Exception {
        StringBuilder actual = new StringBuilder();
        boolean pass = true;
        int areas = 0;
        for (Page page : Page.values()) {
            go(page);
            settle(250);
            int[] result = onEdt(() -> {
                int checked = 0;
                int maxOffset = 0;
                for (JScrollPane scroll : findAll(frame.getContentPane(), JScrollPane.class, Component::isShowing)) {
                    checked++;
                    maxOffset = Math.max(maxOffset, scroll.getViewport().getViewPosition().y);
                }
                return new int[] {checked, maxOffset};
            });
            areas += result[0];
            pass &= result[1] == 0;
            if (actual.length() > 0) {
                actual.append(", ");
            }
            actual.append(page.getLabel()).append(' ').append(result[1]).append(" px");
        }
        return new Outcome(pass, actual + " (largest offset per page; " + areas + " scroll areas checked)");
    }

    private Outcome heatmapDay() throws Exception {
        go(Page.DASHBOARD);
        // expected figures straight from the saved files, not from the screen
        Workspace saved = disk("sam");
        LocalDate today = LocalDate.now();
        LocalDate firstDay = DateUtil.startOfWeek(today).minusWeeks(ActivityHeatmap.WEEKS - 1);
        int expectedTotal = 0;
        LocalDate latest = null;
        for (Activity activity : saved.getActivities()) {
            if (activity.isCompleted() && DateUtil.isWithin(activity.getDate(), firstDay, today)) {
                expectedTotal++;
                if (latest == null || activity.getDate().isAfter(latest)) {
                    latest = activity.getDate();
                }
            }
        }
        if (latest == null) {
            throw new IllegalStateException("Sam has no completed activity in the last 53 weeks to click.");
        }
        LocalDate day = latest;
        long expectedOnDay = saved.getActivities().stream()
                .filter(a -> a.isCompleted() && a.getDate().equals(day)).count();
        String shownTotal = onEdt(() -> heatmapFigure("completed in the last year"));

        // find the square by its tooltip, exactly as a user pointing at it would see it
        ActivityHeatmapChart chart = view(ActivityHeatmapChart.class);
        String prefix = day.format(DateUtil.LONG) + " \u00B7 ";
        Object[] found = onEdt(() -> {
            BufferedImage image = new BufferedImage(Math.max(1, chart.getWidth()), Math.max(1, chart.getHeight()),
                    BufferedImage.TYPE_INT_ARGB);
            Graphics2D g = image.createGraphics();
            chart.paint(g);   // paints the squares and registers their hover areas
            g.dispose();
            for (int y = 0; y < chart.getHeight(); y += 2) {
                for (int x = 0; x < chart.getWidth(); x += 2) {
                    String tip = chart.getToolTipText(new MouseEvent(chart, MouseEvent.MOUSE_MOVED, 0, 0, x, y, 0, false));
                    if (tip != null && tip.startsWith(prefix)) {
                        return new Object[] {new Point(x, y), tip};
                    }
                }
            }
            return null;
        });
        if (found == null) {
            return new Outcome(false, "No square with the tooltip \"" + prefix + "...\" was found; heatmap total "
                    + shownTotal + " (expected " + expectedTotal + ")");
        }
        Point point = (Point) found[0];
        String tooltip = (String) found[1];
        String expectedCount = expectedOnDay + (expectedOnDay == 1 ? " activity" : " activities") + " completed";

        onEdt(() -> {
            for (int id : new int[] {MouseEvent.MOUSE_PRESSED, MouseEvent.MOUSE_RELEASED, MouseEvent.MOUSE_CLICKED}) {
                chart.dispatchEvent(new MouseEvent(chart, id, System.currentTimeMillis(), 0, point.x, point.y, 1,
                        false, MouseEvent.BUTTON1));
            }
        });
        settle();
        boolean activitiesShown = isShowing(ActivityView.class);
        String search = activitiesShown ? onEdt(() -> searchField(showing(ActivityView.class)).getText()) : "";
        String algorithm = activitiesShown ? algorithmCaption(view(ActivityView.class)) : "";
        String status = activitiesShown ? onEdt(() -> String.valueOf(find(showing(ActivityView.class), JComboBox.class,
                b -> b.isShowing() && ActivityStatus.COMPLETED.getLabel().equals(b.getSelectedItem())) != null)) : "false";
        String rows = activitiesShown ? visibleText(view(ActivityView.class)) : "";
        String expectedRows = "Showing " + expectedOnDay + " of " + saved.getActivityCount() + " activities";

        boolean pass = String.valueOf(expectedTotal).equals(shownTotal) && tooltip.contains(expectedCount)
                && activitiesShown && search.equals(day.format(DateUtil.ISO))
                && algorithm.startsWith("Binary search for date") && "true".equals(status)
                && rows.contains(expectedRows);
        return new Outcome(pass, "Heatmap total " + shownTotal + " (saved: " + expectedTotal + "); tooltip \""
                + tooltip + "\"; after the click: " + (activitiesShown ? "Activities shown" : "Activities not shown")
                + ", search \"" + search + "\", status filter Completed " + ("true".equals(status) ? "set" : "not set")
                + ", " + (rows.contains(expectedRows) ? "\"" + expectedRows + "\"" : "row count differs")
                + "; caption \"" + (algorithm.length() > 40 ? algorithm.substring(0, 40) + "..." : algorithm) + "\"");
    }

    /** The value shown above a caption in the Dashboard heatmap card, e.g. "completed in the last year". */
    private String heatmapFigure(String caption) {
        for (javax.swing.JLabel label : findAll(showing(DashboardView.class), javax.swing.JLabel.class,
                Component::isShowing)) {
            if (caption.equals(label.getText())) {
                return find((java.awt.Container) label.getParent(), javax.swing.JLabel.class, l -> l != label).getText();
            }
        }
        throw new IllegalStateException("No heatmap figure labelled \"" + caption + "\".");
    }

    private Outcome algorithmLineReadable() throws Exception {
        go(Page.ACTIVITIES);
        ActivityView view = view(ActivityView.class);
        onEdt(() -> {
            choose(view, "Contains"); // UI-26 leaves an exact date search behind
            click(view, "Clear search and filters");
            choose(view, "Exact match");
            searchField(view).setText("morning run");
        });
        settle(500);
        JLabel line = onEdt(() -> find(view, JLabel.class, l -> l.isShowing() && l.getText() != null
                && l.getText().contains("Merge sort by")));
        String text = onEdt(line::getText);
        boolean fits = onEdt(() -> line.getWidth() >= line.getPreferredSize().width);
        onEdt(() -> frame.setSize(MainFrame.MINIMUM_SIZE));
        settle(400);
        // a label that is not right-aligned keeps its beginning; its parent must not cut it either
        boolean startKept = onEdt(() -> line.getHorizontalAlignment() != JLabel.RIGHT && line.getX() >= 0);
        onEdt(() -> {
            frame.setSize(1440, 900);
            choose(view, "Contains");
            searchField(view).setText("");
        });
        settle(500);
        return new Outcome(fits && startKept && text.startsWith("Binary search"), "\"" + text + "\"; at 1440 x 900 "
                + (fits ? "completely visible" : "cut off") + "; at 1024 x 680 the beginning is "
                + (startKept ? "visible" : "cut off"));
    }

    // ================================================================ helpers

    private void start() throws Exception {
        onEdt(() -> {
            FileHandler fileHandler = new FileHandler(dataDir);
            SettingsController settings = new SettingsController(fileHandler);
            ThemeManager.install(settings.isDarkTheme());
            frame = new MainFrame();
            frame.setSize(1440, 900);
            frame.setLocationRelativeTo(null);
            navigation = new NavigationController(frame, fileHandler, settings, Clock.systemDefaultZone());
            navigation.start();
        });
        settle(300);
    }

    private void signIn(String username) throws Exception {
        waitFor("the sign-in screen", () -> findOrNull(frame, LoginView.class, Component::isShowing) != null, 10_000);
        onEdt(() -> {
            LoginView login = find(frame, LoginView.class, Component::isShowing);
            byLabel(login, JTextField.class, "Username").setText(username);
            byLabel(login, JPasswordField.class, "Password").setText(PASSWORD);
            click(login, "Sign in");
        });
        waitForShell();
    }

    private void waitForShell() throws Exception {
        waitFor("the main window after signing in", () -> frame.getContentPane() instanceof AppShell, 20_000);
        settle(300);
    }

    private void go(Page page) throws Exception {
        onEdt(() -> navigation.navigate(page));
        settle();
    }

    private <T extends Component> T view(Class<T> type) throws Exception {
        return onEdt(() -> find(frame, type, Component::isShowing));
    }

    /** Same as {@link #view} for code that already runs on the EDT. */
    private <T extends Component> T showing(Class<T> type) {
        return find(frame, type, Component::isShowing);
    }

    private boolean isShowing(Class<? extends Component> type) throws Exception {
        return onEdt(() -> findOrNull(frame, type, Component::isShowing) != null);
    }

    private ActivityDetailsPanel detailsPanel() {
        return find(frame, ActivityDetailsPanel.class, Component::isShowing);
    }

    /** The value shown on a statistic tile of the visible screen, found by the tile's label. */
    private String stat(String label) throws Exception {
        return onEdt(() -> find(frame, StatCard.class, c -> c.isShowing()
                && label.equals(c.getAccessibleContext().getAccessibleName())).getValue());
    }

    /** Number of distinct x positions of the Dashboard's eight statistic tiles. */
    private int dashboardColumns() throws Exception {
        return onEdt(() -> {
            Set<Integer> xs = new HashSet<>();
            for (StatCard card : findAll(showing(DashboardView.class), StatCard.class, Component::isShowing)) {
                xs.add(card.getX());
            }
            return xs.size();
        });
    }

    private static JTextField searchField(ActivityView view) {
        return find(view, JTextField.class, f -> f.isShowing()
                && "Search activities".equals(f.getAccessibleContext().getAccessibleName()));
    }

    @SuppressWarnings("unchecked")
    private static JComboBox<SortField> sortBox(ActivityView view) {
        return find(view, JComboBox.class, b -> "Sort by".equals(b.getAccessibleContext().getAccessibleName()));
    }

    private static String directionText(ActivityView view) throws Exception {
        return onEdt(() -> find(view, AbstractButton.class, b -> b.isShowing() && b.getToolTipText() != null
                && b.getToolTipText().startsWith("Sort direction")).getText());
    }

    private static String algorithmCaption(ActivityView view) throws Exception {
        return onEdt(() -> {
            for (javax.swing.JLabel label : findAll(view, javax.swing.JLabel.class, Component::isShowing)) {
                String text = label.getText();
                if (text != null && text.toLowerCase().contains("search") && text.contains("ms")) {
                    return text.replaceAll("<[^>]*>", "");
                }
            }
            return "(no algorithm caption found)";
        });
    }

    private static List<Activity> tableRows(ActivityView view) throws Exception {
        return onEdt(() -> {
            List<Activity> rows = new ArrayList<>();
            JTable table = findOrNull(view, JTable.class, t -> t.getModel() instanceof ActivityTableModel);
            if (table == null || !table.isShowing()) {
                return rows;
            }
            ActivityTableModel model = (ActivityTableModel) table.getModel();
            for (int row = 0; row < table.getRowCount(); row++) {
                rows.add(model.getActivityAt(table.convertRowIndexToModel(row)));
            }
            return rows;
        });
    }

    private static boolean tableContains(Component root, String text) throws Exception {
        return onEdt(() -> {
            for (JTable table : findAll((java.awt.Container) root, JTable.class, Component::isShowing)) {
                for (int row = 0; row < table.getRowCount(); row++) {
                    for (int column = 0; column < table.getColumnCount(); column++) {
                        Object value = table.getValueAt(row, column);
                        if (value != null && value.toString().contains(text)) {
                            return true;
                        }
                    }
                }
            }
            return false;
        });
    }

    @SuppressWarnings("unchecked")
    private static JList<Object> milestoneList(GoalView view) {
        return find(view, JList.class, l -> "Milestones".equals(l.getAccessibleContext().getAccessibleName()));
    }

    private static List<Integer> durations(List<Activity> rows) {
        List<Integer> durations = new ArrayList<>();
        rows.forEach(a -> durations.add(a.getDurationMinutes()));
        return durations;
    }

    private static boolean isOrdered(List<Integer> values, boolean ascending) {
        for (int i = 1; i < values.size(); i++) {
            int comparison = Integer.compare(values.get(i - 1), values.get(i));
            if (ascending ? comparison > 0 : comparison < 0) {
                return false;
            }
        }
        return true;
    }

    private void requireCreated() {
        if (createdId < 0) {
            throw new IllegalStateException("The record from UI-04 was not created, so this check could not run.");
        }
    }

    /** Reads an account's records straight from the files on disk, independently of the open window. */
    private Workspace disk(String username) throws IOException {
        FileHandler fileHandler = new FileHandler(dataDir);
        LoadReport report = new LoadReport();
        User user = null;
        for (User candidate : fileHandler.loadUsers(report)) {
            if (candidate.getUsername().equals(username)) {
                user = candidate;
            }
        }
        if (user == null) {
            throw new IllegalStateException("No saved account \"" + username + "\"");
        }
        Workspace workspace = new Workspace(user);
        fileHandler.loadWorkspace(workspace, report);
        if (report.hasWarnings()) {
            throw new IllegalStateException("The saved files produced warnings: " + report.summary());
        }
        return workspace;
    }

    private List<User> loadUsers() throws IOException {
        return new FileHandler(dataDir).loadUsers(new LoadReport());
    }

    private static Activity findByTitle(Workspace workspace, String title) {
        for (Activity activity : workspace.getActivities()) {
            if (activity.getTitle().equals(title)) {
                return activity;
            }
        }
        return null;
    }

    private static Goal findGoal(Workspace workspace, String title) {
        for (Goal goal : workspace.getGoals()) {
            if (goal.getTitle().equals(title)) {
                return goal;
            }
        }
        throw new IllegalStateException("Goal \"" + title + "\" not found");
    }

    private static int indexOfMilestone(Goal goal, String title) {
        for (int i = 0; i < goal.getMilestoneCount(); i++) {
            if (goal.getMilestones().get(i).getTitle().equals(title)) {
                return i;
            }
        }
        return -1;
    }

    private static boolean anyFileContains(Path dir, String text) throws IOException {
        try (Stream<Path> files = Files.walk(dir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(text)) {
                    return true;
                }
            }
        }
        return false;
    }
}
