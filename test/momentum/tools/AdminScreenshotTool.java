package momentum.tools;

import static momentum.tools.SwingDriver.byLabel;
import static momentum.tools.SwingDriver.choose;
import static momentum.tools.SwingDriver.click;
import static momentum.tools.SwingDriver.clickNamed;
import static momentum.tools.SwingDriver.find;
import static momentum.tools.SwingDriver.later;
import static momentum.tools.SwingDriver.onEdt;
import static momentum.tools.SwingDriver.settle;
import static momentum.tools.SwingDriver.waitFor;
import static momentum.tools.SwingDriver.waitForDialog;
import static momentum.tools.SwingDriver.waitUntilClosed;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.Duration;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;

import momentum.controller.ActivityController;
import momentum.controller.ActivityForm;
import momentum.controller.AdminNavigationController.Page;
import momentum.controller.AuthController;
import momentum.controller.NavigationController;
import momentum.controller.SettingsController;
import momentum.model.ActivityStatus;
import momentum.model.Priority;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.ThemeManager;
import momentum.view.AppShell;
import momentum.view.MainFrame;

/**
 * Development tool (run with {@code ant screenshots}): saves a PNG of every Admin Console
 * screen. Like {@link ScreenshotTool} it starts the real application on a temporary data
 * folder. The four demonstration accounts are registered through the real controllers, and
 * the administrator is created through the real set-up form.
 */
public final class AdminScreenshotTool {

    private static final String PASSWORD = "momentum2026";

    private final Path dataDir;
    private final WindowCapture capture;
    private final List<String> written = new ArrayList<>();
    private MainFrame frame;
    private NavigationController navigation;

    private AdminScreenshotTool(Path dataDir, Path outputDir) {
        this.dataDir = dataDir;
        capture = new WindowCapture(outputDir);
    }

    public static void main(String[] args) throws Exception {
        Path output = Path.of(args.length > 0 ? args[0] : "docs/screenshots");
        Files.createDirectories(output);
        Path data = Files.createTempDirectory("momentum-admin-screenshots");
        try {
            AdminScreenshotTool tool = new AdminScreenshotTool(data, output);
            tool.run();
            System.out.println("Admin screenshots written to " + output.toAbsolutePath() + ":");
            tool.written.forEach(name -> System.out.println("  " + name));
        } finally {
            UiReport.deleteRecursively(data);
        }
        System.exit(0);
    }

    private void run() throws Exception {
        FileHandler fileHandler = new FileHandler(dataDir);
        createAccounts(fileHandler);
        onEdt(() -> {
            ThemeManager.install(false);
            frame = new MainFrame();
            frame.setSize(1440, 900);
            navigation = new NavigationController(frame, fileHandler, new SettingsController(fileHandler),
                    Clock.systemDefaultZone());
            navigation.start();
        });
        settle();
        signIn();
        makeChanges();
        capturePages("light", 0);
        captureDialogs();
        captureMinimumSize();
        go(Page.SETTINGS);
        onEdt(() -> choose(frame, "Dark"));
        settle();
        capturePages("dark", 20);
        onEdt(() -> navigation.logout());
        settle();
        onEdt(() -> click(frame, "Admin Login"));
        settle();
        shot("80-admin-login-dark");
        onEdt(() -> navigation.setDarkTheme(false)); // leave the temporary settings in the default state
        settle();
        onEdt(() -> frame.dispose());
    }

    // ================================================================ accounts

    private void createAccounts(FileHandler fileHandler) throws IOException {
        addAccount(fileHandler, "Alex Sharma", "alex", 40);
        addAccount(fileHandler, "Maya Gurung", "maya", 21);
        addAccount(fileHandler, "Sam Rai", "sam", 5);
        addAccount(fileHandler, "Priya Thapa", "priya", 0);
    }

    /** Registers an account; its clock runs some days behind, so the accounts have different creation dates. */
    private void addAccount(FileHandler fileHandler, String name, String username, int daysAgo) throws IOException {
        Clock clock = Clock.offset(Clock.systemDefaultZone(), Duration.ofDays(-daysAgo));
        AuthController auth = new AuthController(fileHandler, clock);
        Workspace workspace = auth.openWorkspace(auth.register(name, username, PASSWORD.toCharArray(),
                PASSWORD.toCharArray())); // adds the sample records, as for any new user
        ActivityController activities = new ActivityController(workspace, fileHandler, clock);
        if (username.equals("maya")) {
            activities.createActivity(form(workspace, "Portfolio website", "Programming", daysAgo, "120"));
            activities.createActivity(form(workspace, "Swimming", "Fitness", daysAgo, "45"));
        } else if (username.equals("sam")) {
            activities.createActivity(form(workspace, "Literature review", "Research", daysAgo, "80"));
        }
    }

    private static ActivityForm form(Workspace workspace, String title, String category, int daysAgo, String minutes) {
        return new ActivityForm(title, "", workspace.findCategoryByName(category).getId(),
                LocalDate.now().minusDays(daysAgo).toString(), minutes, Priority.MEDIUM, ActivityStatus.COMPLETED, 0);
    }

    // ================================================================ steps

    private void signIn() throws Exception {
        onEdt(() -> click(frame, "Admin Login"));
        settle();
        shot("50-admin-login-light");
        onEdt(() -> click(frame, "Set up administrator"));
        settle();
        shot("51-admin-setup-light");
        String text = Files.readString(dataDir.resolve("admin-setup-code.txt"));
        String code = text.substring(text.indexOf(": ") + 2, text.indexOf(": ") + 16);
        onEdt(() -> {
            byLabel(frame, JTextField.class, "Setup code").setText(code);
            byLabel(frame, JTextField.class, "Your name").setText("Nora Admin");
            byLabel(frame, JTextField.class, "Administrator username").setText("nora");
            byLabel(frame, JPasswordField.class, "Password").setText(PASSWORD);
            byLabel(frame, JPasswordField.class, "Confirm password").setText(PASSWORD);
            click(frame, "Create administrator");
        });
        waitFor("the Admin Console", () -> frame.getContentPane() instanceof AppShell, 15_000);
        settle();
    }

    /** A few administrative operations, so the audit log and the account states have something to show. */
    private void makeChanges() throws Exception {
        go(Page.USERS);
        selectRow(2);
        later(() -> click(frame, "Deactivate"));
        JDialog confirm = waitForDialog("Deactivate account?");
        written.add(capture.window(confirm, "62-admin-deactivate-account-light"));
        onEdt(() -> click(confirm, "Deactivate"));
        waitUntilClosed(confirm);

        go(Page.CATEGORIES);
        later(() -> click(frame, "New category"));
        JDialog category = waitForDialog("New category");
        onEdt(() -> {
            find(category, JTextField.class, c -> c.isShowing()).setText("Music");
            click(category, "Create");
        });
        waitUntilClosed(category);
        settle(4000); // until the confirmation message has gone
    }

    private void capturePages(String theme, int offset) throws Exception {
        String[] names = {"overview", "users", "records", "categories", "audit-logs", "system-settings"};
        for (Page page : Page.values()) {
            go(page);
            if (page == Page.USERS || page == Page.RECORDS) {
                selectRow(1);
            }
            shot((52 + offset + page.ordinal()) + "-admin-" + names[page.ordinal()] + "-" + theme);
        }
        go(Page.OVERVIEW);
        written.add(capture.fullPage(frame, (58 + offset) + "-admin-overview-full-" + theme));
    }

    /** Searching all records, creating a record for a chosen user, and the confirmation for deleting an account. */
    private void captureDialogs() throws Exception {
        go(Page.RECORDS);
        onEdt(() -> {
            choose(frame, "Exact match");
            byLabel(frame, JTextField.class, "Search all records").setText("morning run");
        });
        settle(400);
        shot("59-admin-records-binary-search-light");
        later(() -> clickNamed(frame, "View details"));
        JDialog details = waitForDialog(null);
        written.add(capture.window(details, "63-admin-record-details-light"));
        onEdt(details::dispose);
        waitUntilClosed(details);
        onEdt(() -> {
            choose(frame, "Contains");
            byLabel(frame, JTextField.class, "Search all records").setText("");
        });
        settle(400);
        later(() -> click(frame, "New record"));
        JDialog owner = waitForDialog(null);
        written.add(capture.window(owner, "60-admin-record-owner-light"));
        onEdt(owner::dispose);
        waitUntilClosed(owner);

        go(Page.USERS);
        selectRow(3);
        later(() -> clickNamed(frame, "Delete"));
        JDialog delete = waitForDialog("Delete account?");
        written.add(capture.window(delete, "61-admin-delete-account-light"));
        onEdt(delete::dispose);
        waitUntilClosed(delete);
    }

    private void captureMinimumSize() throws Exception {
        onEdt(() -> frame.setSize(MainFrame.MINIMUM_SIZE));
        settle();
        String[] names = {"overview", "users", "records", "categories", "audit-logs", "system-settings"};
        for (Page page : Page.values()) {
            go(page);
            shot((64 + page.ordinal()) + "-admin-" + names[page.ordinal()] + "-minimum-size-light");
        }
        onEdt(() -> frame.setSize(1440, 900));
        settle();
    }

    // ================================================================ helpers

    private void go(Page page) throws Exception {
        onEdt(() -> {
            AbstractButton button = find(frame, AbstractButton.class, b -> page.getLabel().equals(b.getText()));
            button.requestFocusInWindow(); // as a real click does
            button.doClick();
        });
        settle();
    }

    private void selectRow(int row) throws Exception {
        onEdt(() -> find(frame, JTable.class, c -> c.isShowing() && c.getRowCount() > row)
                .setRowSelectionInterval(row, row));
        settle();
    }

    private void shot(String name) throws Exception {
        written.add(capture.window(frame, name));
    }
}
