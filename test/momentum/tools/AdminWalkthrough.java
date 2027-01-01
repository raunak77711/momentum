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
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;

import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.KeyStroke;

import momentum.components.StatCard;
import momentum.controller.AdminNavigationController.Page;
import momentum.controller.AuthController;
import momentum.controller.NavigationController;
import momentum.controller.SettingsController;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.AuditEntry;
import momentum.model.Category;
import momentum.model.Role;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.tools.UiReport.Outcome;
import momentum.util.DateUtil;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.ThemeManager;
import momentum.view.ActivityView;
import momentum.view.AdminAuditView;
import momentum.view.AdminCategoriesView;
import momentum.view.AdminLoginView;
import momentum.view.AdminOverviewView;
import momentum.view.AdminRecordsView;
import momentum.view.AdminSettingsView;
import momentum.view.AdminSetupView;
import momentum.view.AdminUsersView;
import momentum.view.AppShell;
import momentum.view.HomeView;
import momentum.view.LoginView;
import momentum.view.MainFrame;

/**
 * Development tool (run with {@code ant ui-test}): drives the Admin Console the way an
 * administrator would and compares what the screen shows with the files saved on disk.
 * It works like {@link UiWalkthrough} and has its own temporary data folder.
 */
public final class AdminWalkthrough {

    private static final String USER_PASSWORD = "walkthrough1";
    private static final String ADMIN_PASSWORD = "consolekey2026";
    private static final String TITLE = "Added by the administrator";

    private final Path dataDir;
    private final UiReport report = new UiReport();
    private MainFrame frame;
    private NavigationController navigation;

    private AdminWalkthrough(Path dataDir) {
        this.dataDir = dataDir;
    }

    public static void main(String[] args) throws Exception {
        Path file = Path.of(args.length > 0 ? args[0] : "docs/testing/admin-ui-walkthrough-results.md");
        Path data = Files.createTempDirectory("momentum-admin-walkthrough");
        AdminWalkthrough walkthrough = new AdminWalkthrough(data);
        try {
            walkthrough.runAll();
        } finally {
            UiReport.closeAllWindows();
            UiReport.deleteRecursively(data);
        }
        System.exit(walkthrough.report.finish(file, "Admin Console UI walkthrough results", "AdminWalkthrough",
                "Before the first check the ordinary accounts `sam` and `lee` (ten sample records each) are "
                        + "registered through the controllers; their registration form is covered by `UiWalkthrough`."));
    }

    // ================================================================ the walkthrough

    private void runAll() throws Exception {
        register("Sam Rai", "sam");
        register("Lee Gurung", "lee");
        start();
        report.check("AUI-01", "The sign-in screen leads to the administrator sign-in and back",
                "Press Admin Login, then Back to User Login",
                "\"Admin Console\" page with username, password, Sign In and Back to User Login; no way to register an "
                        + "administrator; then the user sign-in again; nobody is signed in",
                this::adminLoginButton);
        report.check("AUI-02", "The first administrator is set up with the one-time code",
                "Set up administrator; wrong code; then the code from admin-setup-code.txt, username \"nora\"",
                "Wrong code refused; then the Admin Console opens; users.csv has one ADMIN; code file deleted; the "
                        + "password is in no saved file",
                this::setUp);
        report.check("AUI-03", "The Overview shows the figures of the stored files",
                "Compare the nine tiles with a separate reading of all files",
                "Users, records, completed, in progress, planned, rate, total, week and month are equal; five recent "
                        + "records and two recent users listed",
                this::overview);
        report.check("AUI-04", "Keyboard navigation between the pages, each opened at the top",
                "Ctrl+1 ... Ctrl+5 and Ctrl+, (invoked through the window's key bindings)",
                "Overview, Users, Activity Records, Categories, Audit Logs and System Settings in turn; scroll position 0",
                this::keyboardNavigation);
        report.check("AUI-05", "Create a record for a chosen user",
                "New record > account \"sam\" > title \"" + TITLE + "\", 45 minutes, today, Completed",
                "Form names the owner @sam; saved only for sam (11 records, lee 10); Overview shows 21 records",
                this::createRecord);
        report.check("AUI-06", "Edit a record, cancel a deletion, delete it and undo the deletion",
                "Edit > duration 50; Delete > Cancel; Delete > Delete; Undo",
                "50 minutes saved; kept after Cancel; removed; back with the same number, owner and duration",
                this::editDeleteUndo);
        report.check("AUI-07", "Filter records by user, category, status and date",
                "\"sam\"; plus \"Fitness\"; plus \"Completed\"; plus \"Today\"; then clear",
                "Each table equals the matching records on disk; clearing shows all 21",
                this::filters);
        report.check("AUI-08", "Search the records of all accounts",
                "Exact match \"morning run\"; Contains \"spaced repetition\"",
                "Binary search finds every record with that title in both accounts; linear search finds the "
                        + "descriptions",
                this::search);
        report.check("AUI-09", "Sort records by date, duration and priority in both directions",
                "Each sort field, then the direction button",
                "Neighbouring rows always in order; 21 rows each time",
                this::sort);
        report.check("AUI-10", "Manage the categories of one account",
                "Account \"lee\": new category \" fitness \", then \"Music\"; delete \"Fitness\" (3 records) by moving "
                        + "them to \"Academics\"",
                "Duplicate refused; \"Music\" saved only for lee; Fitness gone with all 10 records kept; sam unchanged",
                this::categories);
        report.check("AUI-11", "Search and sort accounts; the administrator account is protected",
                "Search \"lee\"; sort by username; select @nora",
                "One row; lee, nora, sam; Deactivate and Delete disabled for @nora; no hash or salt on the page",
                this::accounts);
        report.check("AUI-12", "A deactivated user cannot sign in",
                "Users > @sam > Deactivate; Logout; sign in as \"sam\"",
                "Saved as INACTIVE with 11 records kept; sign-in refused with the reason",
                this::deactivate);
        report.check("AUI-13", "The administrator sign-in rejects a wrong password and an ordinary account",
                "\"nora\" with a wrong password; \"lee\" with the correct password",
                "\"Incorrect administrator username or password.\"; \"This account does not have administrator "
                        + "access...\"; still signed out; set-up no longer offered",
                this::adminLoginRejects);
        report.check("AUI-14", "The ordinary sign-in does not open the console",
                "User sign-in with \"nora\" and the correct password",
                "\"This is an administrator account. Use Admin Login to sign in.\"; still signed out",
                this::adminAtUserLogin);
        report.check("AUI-15", "Sign in as administrator and activate the account again",
                "Admin Login \"nora\"; Users > @sam > Activate",
                "Console opens on the Overview with 1 active user; afterwards ACTIVE is saved and 2 are active",
                this::activate);
        report.check("AUI-16", "Theme and page survive each other",
                "System Settings > Dark, then Light",
                "Dark console colours, System Settings still open, choice saved; light console colours restored",
                this::theme);
        report.check("AUI-17", "The console adapts when the window is resized",
                "Every page at 1440 x 900 and at the minimum 1024 x 680",
                "No page is wider than the window; ID and category columns hidden only when narrow; Logout visible",
                this::resizing);
        report.check("AUI-18", "Create a backup",
                "System Settings > Create backup",
                "One zip file in backups; page shows version, 3 accounts and 21 records",
                this::backup);
        report.check("AUI-19", "Deleting an account needs its username",
                "Users > @lee > Delete; type \"sam\", then \"lee\"",
                "Refused with nothing deleted; then account and folder gone, sam untouched; Overview shows 1 user and "
                        + "11 records",
                this::deleteAccount);
        report.check("AUI-20", "The audit log lists the operations",
                "Audit Logs; filter Account deleted; filter Denied; search \"activity:sam\"",
                "Entries as saved in audit-log.csv, newest first; no password in the file",
                this::auditLog);
        report.check("AUI-21", "After Logout the user finds the changes and only the own workspace",
                "Logout; user sign-in as \"sam\"",
                "Home screen of the user workspace; 11 activities including \"" + TITLE + "\"; no console page",
                this::userAfterwards);
    }

    // ================================================================ sign-in and set-up

    private Outcome adminLoginButton() throws Exception {
        boolean button = onEdt(() -> findOrNull(frame, AbstractButton.class,
                b -> b.isShowing() && "Admin Login".equals(b.getText()) && b.getIcon() != null)) != null;
        onEdt(() -> click(frame, "Admin Login"));
        settle();
        String text = visibleText(view(AdminLoginView.class));
        Set<String> buttons = buttonTexts();
        onEdt(() -> click(frame, "Back to User Login"));
        settle();
        boolean back = isShowing(LoginView.class) && !isShowing(AdminLoginView.class);
        boolean signedOut = onEdt(() -> !(frame.getContentPane() instanceof AppShell));
        boolean pass = button && text.contains("Admin Console") && text.contains("Administrator username")
                && text.contains("Password") && buttons.contains("Sign In") && buttons.contains("Back to User Login")
                && !buttons.contains("Create account") && !buttons.contains("Create an account") && back && signedOut;
        return new Outcome(pass, "Buttons on the page: " + buttons + "; afterwards the "
                + (back ? "user sign-in is shown" : "wrong page is shown") + ", nobody signed in: " + signedOut);
    }

    private Outcome setUp() throws Exception {
        onEdt(() -> click(frame, "Admin Login"));
        settle();
        onEdt(() -> click(frame, "Set up administrator"));
        settle();
        Path codeFile = dataDir.resolve("admin-setup-code.txt");
        String text = Files.readString(codeFile);
        String code = text.substring(text.indexOf(": ") + 2, text.indexOf(": ") + 16);
        AdminSetupView form = view(AdminSetupView.class);
        onEdt(() -> {
            byLabel(form, JTextField.class, "Setup code").setText("AAAA-AAAA-AAAA");
            byLabel(form, JTextField.class, "Your name").setText("Nora Admin");
            byLabel(form, JTextField.class, "Administrator username").setText("nora");
            byLabel(form, JPasswordField.class, "Password").setText(ADMIN_PASSWORD);
            byLabel(form, JPasswordField.class, "Confirm password").setText(ADMIN_PASSWORD);
            click(form, "Create administrator");
        });
        waitFor("the message about the code", () -> textIn(form).contains("This is not the code"), 15_000);
        boolean refused = countRole(Role.ADMIN) == 0;
        onEdt(() -> {
            byLabel(form, JTextField.class, "Setup code").setText(code);
            byLabel(form, JPasswordField.class, "Password").setText(ADMIN_PASSWORD);
            byLabel(form, JPasswordField.class, "Confirm password").setText(ADMIN_PASSWORD);
            click(form, "Create administrator");
        });
        waitForShell();
        boolean open = isShowing(AdminOverviewView.class);
        boolean deleted = !Files.exists(codeFile);
        boolean leaked = anyFileContains(ADMIN_PASSWORD) || anyFileContains(code);
        boolean pass = refused && open && deleted && !leaked && countRole(Role.ADMIN) == 1 && countRole(Role.USER) == 2;
        return new Outcome(pass, "Wrong code: " + (refused ? "refused, no administrator saved" : "accepted")
                + "; then Overview " + (open ? "shown" : "not shown") + ", accounts saved: " + countRole(Role.ADMIN)
                + " ADMIN, " + countRole(Role.USER) + " USER; code file " + (deleted ? "deleted" : "still there")
                + "; password or code found in saved files: " + leaked);
    }

    private Outcome deactivate() throws Exception {
        go(Page.USERS);
        selectRow("Accounts", 1, "@sam");
        later(() -> click(frame, "Deactivate"));
        JDialog dialog = waitForDialog("Deactivate account?");
        onEdt(() -> click(dialog, "Deactivate"));
        waitUntilClosed(dialog);
        boolean inactive = !user("sam").isActive();
        int kept = disk("sam").getActivityCount();
        logout();
        String message = userSignIn("sam", USER_PASSWORD, "deactivated");
        boolean signedOut = onEdt(() -> !(frame.getContentPane() instanceof AppShell));
        return new Outcome(inactive && kept == 11 && signedOut && message.contains("This account has been deactivated."),
                "Saved as " + (inactive ? "INACTIVE" : "ACTIVE") + ", " + kept + " records kept; sign-in: \"" + message
                        + "\"");
    }

    private Outcome adminLoginRejects() throws Exception {
        onEdt(() -> click(frame, "Admin Login"));
        settle();
        String wrong = adminSignIn("nora", "wrongpass1", "Incorrect administrator");
        String ordinary = adminSignIn("lee", USER_PASSWORD, "does not have administrator access");
        boolean signedOut = onEdt(() -> !(frame.getContentPane() instanceof AppShell));
        boolean setupOffered = buttonTexts().contains("Set up administrator");
        onEdt(() -> click(frame, "Back to User Login"));
        settle();
        boolean pass = wrong.contains("Incorrect administrator username or password.")
                && ordinary.contains("This account does not have administrator access.") && signedOut && !setupOffered;
        return new Outcome(pass, "Wrong password: \"" + wrong + "\"; ordinary account: \"" + ordinary
                + "\"; signed out: " + signedOut + "; set-up offered: " + setupOffered);
    }

    private Outcome adminAtUserLogin() throws Exception {
        String message = userSignIn("nora", ADMIN_PASSWORD, "Use Admin Login");
        boolean signedOut = onEdt(() -> !(frame.getContentPane() instanceof AppShell));
        return new Outcome(signedOut && message.contains("This is an administrator account."),
                "\"" + message + "\"; signed out: " + signedOut);
    }

    private Outcome activate() throws Exception {
        onEdt(() -> click(frame, "Admin Login"));
        settle();
        onEdt(() -> {
            AdminLoginView login = find(frame, AdminLoginView.class, Component::isShowing);
            byLabel(login, JTextField.class, "Administrator username").setText("nora");
            byLabel(login, JPasswordField.class, "Password").setText(ADMIN_PASSWORD);
            click(login, "Sign In");
        });
        waitForShell();
        boolean overview = isShowing(AdminOverviewView.class);
        boolean oneActive = visibleText(frame).contains("1 active");
        go(Page.USERS);
        selectRow("Accounts", 1, "@sam");
        onEdt(() -> click(frame, "Activate"));
        settle();
        boolean saved = user("sam").isActive();
        go(Page.OVERVIEW);
        boolean twoActive = visibleText(frame).contains("2 active");
        return new Outcome(overview && oneActive && saved && twoActive, "Overview " + (overview ? "shown" : "not shown")
                + " with \"1 active\": " + oneActive + "; after Activate saved as " + (saved ? "ACTIVE" : "INACTIVE")
                + ", \"2 active\" shown: " + twoActive);
    }

    // ================================================================ overview and navigation

    private Outcome overview() throws Exception {
        go(Page.OVERVIEW);
        LocalDate today = LocalDate.now();
        int total = 0;
        int[] byStatus = new int[ActivityStatus.values().length];
        int minutes = 0;
        int week = 0;
        int month = 0;
        for (String owner : List.of("sam", "lee")) {
            for (Activity activity : disk(owner).getActivities()) {
                total++;
                byStatus[activity.getStatus().ordinal()]++;
                if (activity.getStatus() == ActivityStatus.COMPLETED) {
                    minutes += activity.getDurationMinutes();
                    LocalDate monday = today.minusDays(today.getDayOfWeek().getValue() - 1);
                    if (!activity.getDate().isBefore(monday) && !activity.getDate().isAfter(monday.plusDays(6))) {
                        week += activity.getDurationMinutes();
                    }
                    if (activity.getDate().getYear() == today.getYear()
                            && activity.getDate().getMonth() == today.getMonth()) {
                        month += activity.getDurationMinutes();
                    }
                }
            }
        }
        int completed = byStatus[ActivityStatus.COMPLETED.ordinal()];
        String[] labels = {"Registered users", "Activity records", "Completed", "In progress", "Planned",
                "Completion rate", "Total productive time", "This week", "This month"};
        String[] expected = {"2", String.valueOf(total), String.valueOf(completed),
                String.valueOf(byStatus[ActivityStatus.IN_PROGRESS.ordinal()]),
                String.valueOf(byStatus[ActivityStatus.PLANNED.ordinal()]), Math.round(100.0 * completed / total) + "%",
                DateUtil.formatMinutes(minutes), DateUtil.formatMinutes(week), DateUtil.formatMinutes(month)};
        boolean pass = total == 20;
        StringBuilder actual = new StringBuilder();
        for (int i = 0; i < labels.length; i++) {
            String shown = stat(labels[i]);
            pass &= shown.equals(expected[i]);
            actual.append(labels[i]).append(' ').append(shown).append(" (files: ").append(expected[i]).append("), ");
        }
        List<Integer> rows = onEdt(() -> {
            List<Integer> counts = new ArrayList<>();
            for (JTable table : findAll(frame, JTable.class, Component::isShowing)) {
                counts.add(table.getRowCount());
            }
            return counts;
        });
        return new Outcome(pass && rows.equals(List.of(5, 2)), actual + "rows in the two recent lists: " + rows);
    }

    private Outcome keyboardNavigation() throws Exception {
        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        int[] keys = {KeyEvent.VK_1, KeyEvent.VK_2, KeyEvent.VK_3, KeyEvent.VK_4, KeyEvent.VK_5, KeyEvent.VK_COMMA};
        List<Class<? extends Component>> screens = List.of(AdminOverviewView.class, AdminUsersView.class,
                AdminRecordsView.class, AdminCategoriesView.class, AdminAuditView.class, AdminSettingsView.class);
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
            int scrolled = onEdt(() -> {
                int position = 0;
                for (JScrollPane pane : findAll(frame, JScrollPane.class, Component::isShowing)) {
                    position = Math.max(position, pane.getVerticalScrollBar().getValue());
                }
                return position;
            });
            pass &= showing && scrolled == 0;
            actual.append(i == 0 ? "" : ", ").append(names[i]).append(" -> ")
                    .append(showing ? screens.get(i).getSimpleName() : "wrong screen")
                    .append(scrolled == 0 ? "" : " (scrolled to " + scrolled + ")");
        }
        return new Outcome(pass, actual.toString());
    }

    private Outcome theme() throws Exception {
        go(Page.SETTINGS);
        java.awt.Color light = onEdt(ThemeManager::canvas);
        onEdt(() -> choose(frame, "Dark"));
        settle(600);
        boolean dark = onEdt(ThemeManager::isDark) && onEdt(() -> brightness(ThemeManager.canvas()) < 60);
        boolean open = isShowing(AdminSettingsView.class);
        boolean saved = new SettingsController(new FileHandler(dataDir)).isDarkTheme();
        onEdt(() -> choose(frame, "Light"));
        settle(600);
        boolean restored = onEdt(ThemeManager::canvas).equals(light) && isShowing(AdminSettingsView.class);
        // ivory is slightly yellow; the user workspace is pure white
        boolean ivory = light.getRed() > light.getBlue();
        return new Outcome(dark && open && saved && restored && ivory, "Dark: " + (dark ? "dark" : "light")
                + " colours, System Settings " + (open ? "still open" : "closed") + ", saved setting dark=" + saved
                + "; Light: ivory background restored: " + (restored && ivory));
    }

    private Outcome resizing() throws Exception {
        List<String> tooWide = new ArrayList<>();
        int[] columns = new int[2];
        boolean logout = true;
        for (int i = 0; i < 2; i++) {
            boolean narrow = i == 1;
            onEdt(() -> frame.setSize(narrow ? MainFrame.MINIMUM_SIZE : new java.awt.Dimension(1440, 900)));
            settle(400);
            for (Page page : Page.values()) {
                go(page);
                settle(200);
                if (onEdt(this::contentIsTooWide)) {
                    tooWide.add(page.getLabel() + (narrow ? " (narrow)" : " (wide)"));
                }
                logout &= onEdt(() -> {
                    AbstractButton button = find(frame, AbstractButton.class, b -> "Logout".equals(b.getText()));
                    return button.isShowing() && button.getVisibleRect().height == button.getHeight();
                });
                if (page == Page.RECORDS) {
                    columns[i] = onEdt(() -> table("Activity records").getColumnCount());
                }
            }
        }
        onEdt(() -> frame.setSize(1440, 900));
        settle(400);
        boolean pass = tooWide.isEmpty() && columns[0] == 8 && columns[1] == 6 && logout;
        return new Outcome(pass, "Pages wider than the window: " + (tooWide.isEmpty() ? "none" : tooWide)
                + "; record columns " + columns[0] + " wide, " + columns[1] + " narrow; Logout fully visible: " + logout);
    }

    private boolean contentIsTooWide() {
        for (JScrollPane pane : findAll(frame, JScrollPane.class, Component::isShowing)) {
            if (pane.getViewport().getView().getWidth() > pane.getViewport().getWidth()) {
                return true;
            }
        }
        return false;
    }

    // ================================================================ records

    private Outcome createRecord() throws Exception {
        go(Page.RECORDS);
        later(() -> click(frame, "New record"));
        JDialog owner = waitForDialog("New record");
        onEdt(() -> byLabel(owner, JComboBox.class, "Account").setSelectedItem("sam"));
        later(() -> click(owner, "Continue"));
        JDialog form = waitForDialog("New activity");
        boolean named = visibleText(form).contains("This record will belong to @sam.");
        onEdt(() -> {
            byLabel(form, JTextField.class, "Title").setText(TITLE);
            byLabel(form, JComboBox.class, "Category").setSelectedIndex(1);
            byLabel(form, JTextField.class, "Date").setText(LocalDate.now().toString());
            byLabel(form, JTextField.class, "Duration").setText("45");
            choose(form, "Completed");
            click(form, "Add activity");
        });
        waitUntilClosed(form);
        Activity saved = findByTitle(disk("sam"), TITLE);
        boolean notLee = findByTitle(disk("lee"), TITLE) == null;
        go(Page.OVERVIEW);
        String total = stat("Activity records");
        boolean pass = named && saved != null && saved.getDurationMinutes() == 45 && !saved.isSample() && notLee
                && disk("sam").getActivityCount() == 11 && disk("lee").getActivityCount() == 10 && total.equals("21");
        return new Outcome(pass, "Form named @sam: " + named + "; saved: sam " + disk("sam").getActivityCount()
                + ", lee " + disk("lee").getActivityCount() + " records; new record #"
                + (saved == null ? "?" : saved.getId()) + "; Overview shows " + total);
    }

    private Outcome editDeleteUndo() throws Exception {
        go(Page.RECORDS);
        int id = findByTitle(disk("sam"), TITLE).getId();
        selectRow("Activity records", 2, TITLE);
        later(() -> clickNamed(frame, "Edit"));
        JDialog form = waitForDialog("Edit activity");
        onEdt(() -> {
            byLabel(form, JTextField.class, "Duration").setText("50");
            click(form, "Save changes");
        });
        waitUntilClosed(form);
        int edited = disk("sam").findActivity(id).getDurationMinutes();

        selectRow("Activity records", 2, TITLE);
        later(() -> clickNamed(frame, "Delete"));
        JDialog first = waitForDialog(null);
        onEdt(() -> click(first, "Cancel"));
        waitUntilClosed(first);
        boolean kept = disk("sam").findActivity(id) != null;
        later(() -> clickNamed(frame, "Delete"));
        JDialog second = waitForDialog(null);
        onEdt(() -> click(second, "Delete"));
        waitUntilClosed(second);
        boolean deleted = disk("sam").findActivity(id) == null;

        onEdt(() -> click(frame, "Undo"));
        settle();
        Activity restored = disk("sam").findActivity(id);
        boolean back = restored != null && restored.getTitle().equals(TITLE) && restored.getDurationMinutes() == 50;
        boolean pass = edited == 50 && kept && deleted && back && disk("lee").getActivityCount() == 10;
        return new Outcome(pass, "Duration saved: " + edited + "; after Cancel " + (kept ? "kept" : "deleted")
                + "; after Delete " + (deleted ? "removed" : "still there") + "; after Undo record #" + id + " of sam "
                + (back ? "is back with 50 minutes" : "is missing or different"));
    }

    private Outcome filters() throws Exception {
        go(Page.RECORDS);
        String today = LocalDate.now().toString();
        StringBuilder actual = new StringBuilder();
        boolean pass = true;
        String[] names = {"Filter by user", "Filter by category", "Filter by status", "Filter by date"};
        String[] values = {"sam", "Fitness", "Completed", "Today"};
        for (int step = 0; step < names.length; step++) {
            selectItem(names[step], values[step]);
            settle();
            List<String> expected = new ArrayList<>();
            Workspace sam = disk("sam");
            for (Activity activity : sam.getActivities()) {
                Category category = sam.findCategory(activity.getCategoryId());
                boolean matches = (step < 1 || category.getName().equals("Fitness"))
                        && (step < 2 || activity.getStatus() == ActivityStatus.COMPLETED)
                        && (step < 3 || activity.getDate().toString().equals(today));
                if (matches) {
                    expected.add("@sam " + activity.getTitle());
                }
            }
            List<String> shown = ownersAndTitles();
            pass &= !shown.isEmpty() && sorted(shown).equals(sorted(expected));
            actual.append(values[step]).append(": ").append(shown.size()).append(" rows (files: ")
                    .append(expected.size()).append("); ");
        }
        onEdt(() -> click(frame, "Clear search and filters"));
        settle();
        int all = ownersAndTitles().size();
        return new Outcome(pass && all == 21, actual + "after clearing: " + all);
    }

    private Outcome search() throws Exception {
        go(Page.RECORDS);
        onEdt(() -> {
            choose(frame, "Exact match");
            byLabel(frame, JTextField.class, "Search all records").setText("morning run");
        });
        settle(500);
        List<String> exact = ownersAndTitles();
        String binary = visibleText(frame);
        onEdt(() -> {
            choose(frame, "Contains");
            byLabel(frame, JTextField.class, "Search all records").setText("spaced repetition");
        });
        settle(500);
        List<String> contains = ownersAndTitles();
        String linear = visibleText(frame);
        onEdt(() -> click(frame, "Clear search and filters"));
        settle();
        List<String> expectedExact = new ArrayList<>();
        List<String> expectedContains = new ArrayList<>();
        for (String owner : List.of("sam", "lee")) {
            for (Activity activity : disk(owner).getActivities()) {
                if (activity.getTitle().equalsIgnoreCase("morning run")) {
                    expectedExact.add("@" + owner + " " + activity.getTitle());
                }
                if (activity.getDescription().toLowerCase().contains("spaced repetition")) {
                    expectedContains.add("@" + owner + " " + activity.getTitle());
                }
            }
        }
        boolean pass = !exact.isEmpty() && sorted(exact).equals(sorted(expectedExact))
                && binary.contains("Binary search for title") && !contains.isEmpty()
                && sorted(contains).equals(sorted(expectedContains)) && linear.contains("Linear search");
        return new Outcome(pass, "Exact: " + exact.size() + " rows (files: " + expectedExact.size() + "), caption names "
                + "binary search: " + binary.contains("Binary search for title") + "; Contains: " + contains
                + ", caption names linear search: " + linear.contains("Linear search"));
    }

    private Outcome sort() throws Exception {
        go(Page.RECORDS);
        StringBuilder actual = new StringBuilder();
        boolean pass = true;
        for (String field : List.of("Date", "Duration", "Priority")) {
            selectItem("Sort by", field);
            settle();
            for (int direction = 0; direction < 2; direction++) {
                List<Long> keys = sortKeys(field);
                boolean up = true;
                boolean down = true;
                for (int i = 1; i < keys.size(); i++) {
                    up &= keys.get(i - 1) <= keys.get(i);
                    down &= keys.get(i - 1) >= keys.get(i);
                }
                String button = onEdt(() -> find(frame, AbstractButton.class, b -> b.isShowing()
                        && b.getToolTipText() != null && b.getToolTipText().startsWith("Sort direction")).getToolTipText());
                boolean ascending = button.contains("ascending");
                pass &= keys.size() == 21 && (ascending ? up : down);
                actual.append(field).append(ascending ? " ascending" : " descending").append(": ")
                        .append((ascending ? up : down) ? "in order" : "NOT in order").append("; ");
                onEdt(() -> find(frame, AbstractButton.class, b -> b.isShowing() && b.getToolTipText() != null
                        && b.getToolTipText().startsWith("Sort direction")).doClick());
                settle();
            }
        }
        selectItem("Sort by", "Date");
        settle();
        return new Outcome(pass, actual + "21 rows each time");
    }

    /** The sorted column as numbers; the record itself is looked up on disk by owner and number. */
    private List<Long> sortKeys(String field) throws Exception {
        List<String[]> rows = onEdt(() -> {
            JTable table = table("Activity records");
            List<String[]> cells = new ArrayList<>();
            for (int row = 0; row < table.getRowCount(); row++) {
                cells.add(new String[] {table.getValueAt(row, 0).toString(), table.getValueAt(row, 1).toString()});
            }
            return cells;
        });
        List<Long> keys = new ArrayList<>();
        Workspace sam = disk("sam");
        Workspace lee = disk("lee");
        for (String[] row : rows) {
            Activity activity = (row[1].equals("@sam") ? sam : lee).findActivity(Integer.parseInt(row[0]));
            keys.add(switch (field) {
                case "Date" -> activity.getDate().toEpochDay();
                case "Duration" -> (long) activity.getDurationMinutes();
                default -> (long) activity.getPriority().ordinal();
            });
        }
        return keys;
    }

    // ================================================================ categories and accounts

    private Outcome categories() throws Exception {
        go(Page.CATEGORIES);
        selectItem("Account", "lee");
        settle();
        later(() -> click(frame, "New category"));
        JDialog add = waitForDialog("New category");
        onEdt(() -> {
            byLabel(add, JTextField.class, "Category name").setText(" fitness ");
            click(add, "Create");
        });
        settle();
        boolean refused = visibleText(add).contains("already exists") && disk("lee").getCategories().size() == 6;
        onEdt(() -> {
            byLabel(add, JTextField.class, "Category name").setText("Music");
            click(add, "Create");
        });
        waitUntilClosed(add);
        boolean onlyLee = disk("lee").findCategoryByName("Music") != null && disk("sam").findCategoryByName("Music") == null;

        selectRow(null, 0, "Fitness");
        later(() -> clickNamed(frame, "Delete (Delete)"));
        JDialog move = waitForDialog(null);
        onEdt(() -> {
            JComboBox<?> target = find(move, JComboBox.class, Component::isShowing);
            for (int i = 0; i < target.getItemCount(); i++) {
                if (target.getItemAt(i).toString().equals("Academics")) {
                    target.setSelectedIndex(i);
                }
            }
            click(move, "Move and delete");
        });
        waitUntilClosed(move);
        Workspace lee = disk("lee");
        Workspace sam = disk("sam");
        long inAcademics = lee.getActivities().stream()
                .filter(a -> a.getCategoryId() == lee.findCategoryByName("Academics").getId()).count();
        boolean moved = lee.findCategoryByName("Fitness") == null && lee.getActivityCount() == 10 && inAcademics == 4;
        boolean samKept = sam.findCategoryByName("Fitness") != null && sam.getCategories().size() == 6;
        return new Outcome(refused && onlyLee && moved && samKept, "Duplicate " + (refused ? "refused" : "accepted")
                + "; \"Music\" only for lee: " + onlyLee + "; lee: Fitness "
                + (lee.findCategoryByName("Fitness") == null ? "deleted" : "still there") + ", " + lee.getActivityCount()
                + " records, " + inAcademics + " in Academics; sam: " + sam.getCategories().size()
                + " categories with Fitness: " + (sam.findCategoryByName("Fitness") != null));
    }

    private Outcome accounts() throws Exception {
        go(Page.USERS);
        onEdt(() -> byLabel(frame, JTextField.class, "Search accounts").setText("lee"));
        settle();
        List<String> found = column("Accounts", 1);
        onEdt(() -> byLabel(frame, JTextField.class, "Search accounts").setText(""));
        selectItem("Sort accounts by", "Username");
        settle();
        List<String> sorted = column("Accounts", 1);
        selectRow("Accounts", 1, "@nora");
        boolean locked = onEdt(() -> {
            AdminUsersView page = find(frame, AdminUsersView.class, Component::isShowing);
            return !find(page, AbstractButton.class, b -> "Deactivate".equals(b.getText())).isEnabled()
                    && !find(page, AbstractButton.class, b -> "Delete".equals(b.getText())).isEnabled();
        });
        boolean secret = false;
        StringBuilder cells = new StringBuilder(visibleText(frame));
        for (int i = 0; i < 6; i++) {
            cells.append(column("Accounts", i));
        }
        for (User user : loadUsers()) {
            secret |= cells.indexOf(user.getPasswordHash()) >= 0 || cells.indexOf(user.getSalt()) >= 0;
        }
        selectItem("Sort accounts by", "Date registered");
        settle();
        boolean pass = found.equals(List.of("@lee")) && sorted.equals(List.of("@lee", "@nora", "@sam")) && locked && !secret;
        return new Outcome(pass, "Search: " + found + "; by username: " + sorted + "; buttons for @nora "
                + (locked ? "disabled" : "enabled") + "; hash or salt on the page: " + secret);
    }

    private Outcome deleteAccount() throws Exception {
        go(Page.USERS);
        selectRow("Accounts", 1, "@lee");
        later(() -> click(frame, "Delete"));
        JDialog dialog = waitForDialog("Delete account?");
        onEdt(() -> {
            find(dialog, JTextField.class, Component::isShowing).setText("sam");
            click(dialog, "Delete account");
        });
        settle();
        boolean refused = onEdt(dialog::isShowing) && loadUsers().size() == 3 && disk("lee").getActivityCount() == 10;
        onEdt(() -> {
            find(dialog, JTextField.class, Component::isShowing).setText("lee");
            click(dialog, "Delete account");
        });
        waitUntilClosed(dialog);
        List<String> left = new ArrayList<>();
        for (User user : loadUsers()) {
            left.add(user.getUsername());
        }
        boolean folder = Files.exists(dataDir.resolve("users").resolve("lee"));
        go(Page.OVERVIEW);
        String users = stat("Registered users");
        String records = stat("Activity records");
        boolean pass = refused && left.equals(List.of("sam", "nora")) && !folder
                && disk("sam").getActivityCount() == 11 && users.equals("1") && records.equals("11");
        return new Outcome(pass, "Typed \"sam\": " + (refused ? "refused, nothing deleted" : "accepted")
                + "; typed \"lee\": accounts left " + left + ", folder of lee " + (folder ? "still there" : "removed")
                + "; Overview: " + users + " user, " + records + " records");
    }

    // ================================================================ settings and audit log

    private Outcome backup() throws Exception {
        go(Page.SETTINGS);
        String text = visibleText(frame);
        later(() -> click(frame, "Create backup"));
        JDialog done = waitForDialog("Backup created");
        onEdt(() -> click(done, "OK"));
        waitUntilClosed(done);
        List<Path> files;
        try (Stream<Path> list = Files.list(dataDir.resolve("backups"))) {
            files = list.toList();
        }
        long bytes = files.isEmpty() ? 0 : Files.size(files.get(0));
        boolean facts = text.contains(NavigationController.APP_VERSION) && text.contains("Registered accounts | ")
                && text.contains("| 3 | ") && text.contains("| 21 | ");
        boolean pass = files.size() == 1 && files.get(0).toString().endsWith(".zip") && bytes > 1000 && facts;
        return new Outcome(pass, files.size() + " file in backups (" + bytes + " bytes); version, 3 accounts and "
                + "21 records shown: " + facts);
    }

    private Outcome auditLog() throws Exception {
        go(Page.AUDIT);
        List<AuditEntry> saved = new FileHandler(dataDir).loadAuditLog(new LoadReport());
        List<String> actions = column("Audit log", 2);
        boolean same = actions.size() == saved.size();
        for (int i = 0; same && i < actions.size(); i++) {
            same = actions.get(i).equals(saved.get(saved.size() - 1 - i).action().toString());
        }
        selectItem("Filter by action", AuditEntry.Action.ACCOUNT_DELETED.toString());
        settle();
        List<String> deleted = column("Audit log", 3);
        selectItem("Filter by action", "All actions");
        selectItem("Filter by outcome", AuditEntry.Outcome.DENIED.toString());
        settle();
        List<String> denied = column("Audit log", 2);
        selectItem("Filter by outcome", "All outcomes");
        onEdt(() -> byLabel(frame, JTextField.class, "Search the audit log").setText("activity:sam"));
        settle();
        List<String> records = column("Audit log", 2);
        onEdt(() -> byLabel(frame, JTextField.class, "Search the audit log").setText(""));
        String file = Files.readString(dataDir.resolve("audit-log.csv"));
        boolean secret = file.contains(ADMIN_PASSWORD) || file.contains(USER_PASSWORD) || file.contains("wrongpass1");
        boolean pass = same && deleted.equals(List.of("account:lee")) && denied.size() == 2 && records.size() == 4
                && !secret;
        return new Outcome(pass, actions.size() + " entries, same as the file: " + same + "; Account deleted: " + deleted
                + "; Denied: " + denied + "; activity:sam: " + records + "; password in the file: " + secret);
    }

    private Outcome userAfterwards() throws Exception {
        logout();
        onEdt(() -> {
            LoginView login = find(frame, LoginView.class, Component::isShowing);
            byLabel(login, JTextField.class, "Username").setText("sam");
            byLabel(login, JPasswordField.class, "Password").setText(USER_PASSWORD);
            click(login, "Sign in");
        });
        waitForShell();
        boolean home = isShowing(HomeView.class);
        String title = onEdt(frame::getTitle);
        onEdt(() -> navigation.navigate(NavigationController.Page.ACTIVITIES));
        settle();
        ActivityView activities = view(ActivityView.class);
        List<String> titles = onEdt(() -> {
            JTable table = find(activities, JTable.class, Component::isShowing);
            List<String> cells = new ArrayList<>();
            for (int row = 0; row < table.getRowCount(); row++) {
                cells.add(table.getValueAt(row, 1).toString());
            }
            return cells;
        });
        Set<String> buttons = buttonTexts();
        boolean console = buttons.contains("Users") || buttons.contains("Audit Logs") || buttons.contains("Overview");
        boolean pass = home && titles.size() == 11 && titles.contains(TITLE) && !console && !title.contains("Admin");
        return new Outcome(pass, "Home shown: " + home + "; window title \"" + title + "\"; " + titles.size()
                + " activities, \"" + TITLE + "\" listed: " + titles.contains(TITLE) + "; console pages offered: " + console);
    }

    // ================================================================ driving the application

    private void register(String name, String username) throws IOException {
        AuthController auth = new AuthController(new FileHandler(dataDir), Clock.systemDefaultZone());
        auth.openWorkspace(auth.register(name, username, USER_PASSWORD.toCharArray(), USER_PASSWORD.toCharArray()));
    }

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

    /** Presses the sidebar button of a page. */
    private void go(Page page) throws Exception {
        onEdt(() -> click(frame, page.getLabel()));
        settle();
    }

    private void logout() throws Exception {
        onEdt(() -> click(frame, "Logout"));
        waitFor("the sign-in screen", () -> findOrNull(frame, LoginView.class, Component::isShowing) != null, 10_000);
        settle();
    }

    /** Tries the user sign-in and returns the message that contains the expected words. */
    private String userSignIn(String username, String password, String expected) throws Exception {
        LoginView login = view(LoginView.class);
        onEdt(() -> {
            byLabel(login, JTextField.class, "Username").setText(username);
            byLabel(login, JPasswordField.class, "Password").setText(password);
            click(login, "Sign in");
        });
        waitFor("the message \"" + expected + "\"", () -> textIn(login).contains(expected), 15_000);
        return messageWith(visibleText(login), expected);
    }

    private String adminSignIn(String username, String password, String expected) throws Exception {
        AdminLoginView login = view(AdminLoginView.class);
        onEdt(() -> {
            byLabel(login, JTextField.class, "Administrator username").setText(username);
            byLabel(login, JPasswordField.class, "Password").setText(password);
            click(login, "Sign In");
        });
        waitFor("the message \"" + expected + "\"", () -> textIn(login).contains(expected), 15_000);
        return messageWith(visibleText(login), expected);
    }

    private static String messageWith(String text, String expected) {
        for (String part : text.split(" \\| ")) {
            if (part.contains(expected)) {
                return part;
            }
        }
        return text;
    }

    private void waitForShell() throws Exception {
        waitFor("the main window after signing in", () -> frame.getContentPane() instanceof AppShell, 20_000);
        settle(300);
    }

    // ================================================================ reading the screen

    private <T extends Component> T view(Class<T> type) throws Exception {
        return onEdt(() -> find(frame, type, Component::isShowing));
    }

    private boolean isShowing(Class<? extends Component> type) throws Exception {
        return onEdt(() -> findOrNull(frame, type, Component::isShowing) != null);
    }

    private String stat(String label) throws Exception {
        return onEdt(() -> find(frame, StatCard.class, c -> c.isShowing()
                && label.equals(c.getAccessibleContext().getAccessibleName())).getValue());
    }

    private Set<String> buttonTexts() throws Exception {
        return onEdt(() -> {
            Set<String> texts = new LinkedHashSet<>();
            for (AbstractButton button : findAll(frame, AbstractButton.class, Component::isShowing)) {
                if (button.getText() != null && !button.getText().isBlank()) {
                    texts.add(button.getText());
                }
            }
            return texts;
        });
    }

    /** The visible table with this accessible name, or the first visible table for null. */
    private JTable table(String name) {
        return find(frame, JTable.class, t -> t.isShowing()
                && (name == null || name.equals(t.getAccessibleContext().getAccessibleName())));
    }

    private List<String> column(String table, int column) throws Exception {
        return onEdt(() -> {
            JTable found = findOrNull(frame, JTable.class, t -> t.isShowing()
                    && table.equals(t.getAccessibleContext().getAccessibleName()));
            List<String> cells = new ArrayList<>();
            for (int row = 0; found != null && row < found.getRowCount(); row++) {
                cells.add(found.getValueAt(row, column).toString());
            }
            return cells;
        });
    }

    private List<String> ownersAndTitles() throws Exception {
        List<String> owners = column("Activity records", 1);
        List<String> titles = column("Activity records", 2);
        List<String> rows = new ArrayList<>();
        for (int i = 0; i < owners.size(); i++) {
            rows.add(owners.get(i) + " " + titles.get(i));
        }
        return rows;
    }

    private void selectRow(String table, int column, String text) throws Exception {
        onEdt(() -> {
            JTable found = table(table);
            for (int row = 0; row < found.getRowCount(); row++) {
                if (found.getValueAt(row, column).toString().equals(text)) {
                    found.setRowSelectionInterval(row, row);
                    return;
                }
            }
            throw new IllegalStateException("No row \"" + text + "\"");
        });
        settle(100);
    }

    /** Chooses an entry of a drop-down list by its text. */
    private void selectItem(String label, String text) throws Exception {
        onEdt(() -> {
            JComboBox<?> box = byLabel(frame, JComboBox.class, label);
            for (int i = 0; i < box.getItemCount(); i++) {
                if (box.getItemAt(i).toString().equals(text)) {
                    box.setSelectedIndex(i);
                    return;
                }
            }
            throw new IllegalStateException("\"" + label + "\" has no entry \"" + text + "\"");
        });
    }

    private static int brightness(java.awt.Color color) {
        return (color.getRed() + color.getGreen() + color.getBlue()) / 3;
    }

    // ================================================================ reading the files

    private List<User> loadUsers() throws IOException {
        return new FileHandler(dataDir).loadUsers(new LoadReport());
    }

    private User user(String username) throws IOException {
        for (User user : loadUsers()) {
            if (user.getUsername().equals(username)) {
                return user;
            }
        }
        throw new IllegalStateException("No saved account \"" + username + "\"");
    }

    private int countRole(Role role) throws IOException {
        int count = 0;
        for (User user : loadUsers()) {
            count += user.getRole() == role ? 1 : 0;
        }
        return count;
    }

    /** Reads an account's records straight from the files, independently of the open window. */
    private Workspace disk(String username) throws IOException {
        Workspace workspace = new Workspace(user(username));
        LoadReport loadReport = new LoadReport();
        new FileHandler(dataDir).loadWorkspace(workspace, loadReport);
        if (loadReport.hasWarnings()) {
            throw new IllegalStateException("The saved files produced warnings: " + loadReport.summary());
        }
        return workspace;
    }

    private static Activity findByTitle(Workspace workspace, String title) {
        for (Activity activity : workspace.getActivities()) {
            if (activity.getTitle().equals(title)) {
                return activity;
            }
        }
        return null;
    }

    private boolean anyFileContains(String text) throws IOException {
        try (Stream<Path> files = Files.walk(dataDir)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                if (new String(Files.readAllBytes(file), StandardCharsets.UTF_8).contains(text)) {
                    return true;
                }
            }
        }
        return false;
    }

    private static List<String> sorted(List<String> values) {
        List<String> copy = new ArrayList<>(values);
        copy.sort(null);
        return copy;
    }
}
