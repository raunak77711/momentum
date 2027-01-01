package momentum.tools;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.lang.reflect.InvocationTargetException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

import javax.swing.AbstractButton;
import javax.swing.JDialog;
import javax.swing.JPasswordField;
import javax.swing.JTable;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;

import momentum.controller.AuthController;
import momentum.controller.NavigationController;
import momentum.controller.NavigationController.Page;
import momentum.controller.SettingsController;
import momentum.util.FileHandler;
import momentum.util.ThemeManager;
import momentum.view.ActivityView;
import momentum.view.AppShell;
import momentum.view.LoginView;
import momentum.view.MainFrame;

/**
 * Development tool (run with {@code ant screenshots}): starts the real application on a
 * temporary data folder, signs in through the real login form and saves a PNG of every
 * screen in the light and dark theme to docs/screenshots. The images are therefore
 * genuine renderings of the current code, not mock-ups. The temporary folder is deleted
 * afterwards, so no personal data is involved.
 */
public final class ScreenshotTool {

    private static final String USERNAME = "alex";
    private static final char[] PASSWORD = "momentum2026".toCharArray();

    private final Path outputDir;
    private final WindowCapture capture;
    private final List<String> written = new ArrayList<>();
    private MainFrame frame;
    private NavigationController navigation;

    private ScreenshotTool(Path outputDir) {
        this.outputDir = outputDir;
        capture = new WindowCapture(outputDir);
    }

    public static void main(String[] args) throws Exception {
        Path output = Path.of(args.length > 0 ? args[0] : "docs/screenshots");
        Files.createDirectories(output);
        Path data = Files.createTempDirectory("momentum-screenshots");
        try {
            new ScreenshotTool(output).run(data);
        } finally {
            UiReport.deleteRecursively(data);
        }
        System.exit(0);
    }

    private void run(Path dataDir) throws Exception {
        FileHandler fileHandler = new FileHandler(dataDir);
        // a demonstration account; the sample records are added on first sign-in, as for any new user
        new AuthController(fileHandler, Clock.systemDefaultZone()).register("Alex Sharma", USERNAME, PASSWORD.clone(),
                PASSWORD.clone());

        onEdt(() -> {
            SettingsController settings = new SettingsController(fileHandler);
            ThemeManager.install(false);
            frame = new MainFrame();
            frame.setSize(1440, 900);
            navigation = new NavigationController(frame, fileHandler, settings, Clock.systemDefaultZone());
            navigation.start();
        });
        settle();
        capture("01-login-light");
        onEdt(() -> clickButton(frame, "Create an account"));
        settle();
        capture("02-register-light");
        onEdt(() -> clickButton(frame, "Sign in"));
        settle();
        signIn();

        capturePages("light");
        captureActivityStates();
        captureFullPage(Page.DASHBOARD, "13-dashboard-full-light");
        captureFullPage(Page.HOME, "14-home-full-light");
        captureNarrow();
        captureActivityForm();

        onEdt(() -> navigation.setDarkTheme(true));
        settle();
        capturePages("dark");
        captureFullPage(Page.DASHBOARD, "29-dashboard-full-dark");
        onEdt(() -> navigation.logout());
        settle();
        capture("40-login-dark");
        onEdt(() -> navigation.setDarkTheme(false)); // leave the temporary settings in the default state
        settle();
        onEdt(() -> frame.dispose());
        System.out.println("Screenshots written to " + outputDir.toAbsolutePath() + ":");
        written.forEach(name -> System.out.println("  " + name));
    }

    // ================================================================ steps

    private void signIn() throws Exception {
        onEdt(() -> {
            LoginView login = find(frame, LoginView.class, c -> true);
            find(login, JTextField.class, c -> !(c instanceof JPasswordField)).setText(USERNAME);
            find(login, JPasswordField.class, c -> true).setText(new String(PASSWORD));
            clickButton(login, "Sign in");
        });
        long deadline = System.currentTimeMillis() + 15_000;
        while (!(frame.getContentPane() instanceof AppShell)) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("Sign-in did not finish within 15 seconds.");
            }
            Thread.sleep(100);
        }
        settle();
    }

    private void capturePages(String theme) throws Exception {
        String[] names = {"03-home", "04-dashboard", "05-activities", "06-goals", "07-categories", "08-settings"};
        Page[] pages = {Page.HOME, Page.DASHBOARD, Page.ACTIVITIES, Page.GOALS, Page.CATEGORIES, Page.SETTINGS};
        String prefix = theme.equals("dark") ? "2" : "0";
        for (int i = 0; i < pages.length; i++) {
            Page page = pages[i];
            onEdt(() -> navigation.navigate(page));
            settle();
            if (page == Page.ACTIVITIES) {
                onEdt(() -> selectFirstRow(frame));
                settle();
            }
            capture(prefix + names[i].substring(1) + "-" + theme);
        }
    }

    /** Activities screen with an exact (binary) search and a partial (linear) search. */
    private void captureActivityStates() throws Exception {
        onEdt(() -> navigation.navigate(Page.ACTIVITIES));
        settle();
        onEdt(() -> {
            ActivityView view = find(frame, ActivityView.class, c -> true);
            clickButton(view, "Exact match", true);
            JTextField search = find(view, JTextField.class, c -> !(c instanceof JPasswordField) && c.isShowing());
            search.setText("morning run");
        });
        settle(400);
        capture("10-activities-binary-search-light");
        onEdt(() -> {
            ActivityView view = find(frame, ActivityView.class, c -> true);
            clickButton(view, "Contains", true);
            JTextField search = find(view, JTextField.class, c -> !(c instanceof JPasswordField) && c.isShowing());
            search.setText("run");
        });
        settle(400);
        capture("11-activities-linear-search-light");
        onEdt(() -> {
            ActivityView view = find(frame, ActivityView.class, c -> true);
            find(view, JTextField.class, c -> !(c instanceof JPasswordField) && c.isShowing()).setText("");
        });
        settle(300);
    }

    /**
     * Renders the whole page body at its full height (a window cannot be taller than the
     * screen, so the page panel is painted on its own, without the sidebar).
     */
    private void captureFullPage(Page page, String name) throws Exception {
        onEdt(() -> navigation.navigate(page));
        settle();
        written.add(capture.fullPage(frame, name));
        settle();
    }

    private void captureNarrow() throws Exception {
        onEdt(() -> frame.setSize(MainFrame.MINIMUM_SIZE));
        onEdt(() -> navigation.navigate(Page.DASHBOARD));
        settle();
        capture("15-dashboard-minimum-size-light");
        onEdt(() -> navigation.navigate(Page.ACTIVITIES));
        settle();
        capture("16-activities-minimum-size-light");
        captureFullPage(Page.HOME, "17-home-minimum-size-full-light");
        captureFullPage(Page.DASHBOARD, "18-dashboard-minimum-size-full-light");
        onEdt(() -> frame.setSize(1440, 900));
        settle();
        // what a click on yesterday's square in the Dashboard heatmap opens (a sample record is completed then)
        onEdt(() -> navigation.openCompletedOn(LocalDate.now().minusDays(1)));
        settle();
        capture("19-activities-heatmap-day-light");
    }

    /** The New activity dialog, empty and after pressing save with an empty title. */
    private void captureActivityForm() throws Exception {
        onEdt(() -> navigation.navigate(Page.ACTIVITIES));
        settle();
        SwingUtilities.invokeLater(() -> clickButton(frame, "New activity"));
        JDialog dialog = waitForDialog();
        settle();
        captureWindow(dialog, "12-activity-form-light");
        onEdt(() -> clickButton(dialog, "Add activity"));
        settle();
        captureWindow(dialog, "12b-activity-form-validation-light");
        onEdt(dialog::dispose);
        settle();
    }

    // ================================================================ capture helpers

    private void capture(String name) throws Exception {
        captureWindow(frame, name);
    }

    private void captureWindow(Window window, String name) throws Exception {
        written.add(capture.window(window, name));
    }

    private static void settle() throws Exception {
        settle(250);
    }

    /** Lets queued layout and repaint events run (pages re-measure after their width changes). */
    private static void settle(long millis) throws Exception {
        for (int i = 0; i < 4; i++) {
            SwingUtilities.invokeAndWait(() -> {
                for (Window window : Window.getWindows()) {
                    if (window.isShowing()) {
                        window.validate();
                    }
                }
            });
            Thread.sleep(millis / 4);
        }
    }

    private static void onEdt(Runnable runnable) throws InterruptedException, InvocationTargetException {
        SwingUtilities.invokeAndWait(runnable);
    }

    private static JDialog waitForDialog() throws InterruptedException {
        for (int i = 0; i < 100; i++) {
            for (Window window : Window.getWindows()) {
                if (window instanceof JDialog dialog && dialog.isShowing()) {
                    return dialog;
                }
            }
            Thread.sleep(100);
        }
        throw new IllegalStateException("The dialog did not open.");
    }

    // ================================================================ component search

    private static <T extends Component> T find(Container root, Class<T> type, Predicate<T> condition) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && condition.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T found = findOrNull(container, type, condition);
                if (found != null) {
                    return found;
                }
            }
        }
        throw new IllegalStateException("No " + type.getSimpleName() + " found");
    }

    private static <T extends Component> T findOrNull(Container root, Class<T> type, Predicate<T> condition) {
        try {
            return find(root, type, condition);
        } catch (IllegalStateException e) {
            return null;
        }
    }

    private static void clickButton(Container root, String text) {
        clickButton(root, text, false);
    }

    /** Clicks a button by its text; for the segmented control, selects the option with that label. */
    private static void clickButton(Container root, String text, boolean segmented) {
        if (segmented) {
            momentum.components.SegmentedControl<?> control = find(root, momentum.components.SegmentedControl.class,
                    c -> c.isShowing() && optionLabels(c).contains(text));
            selectOption(control, text);
            return;
        }
        find(root, AbstractButton.class, b -> text.equals(b.getText()) && b.isShowing()).doClick();
    }

    private static List<String> optionLabels(momentum.components.SegmentedControl<?> control) {
        List<String> labels = new ArrayList<>();
        for (Object option : control.getOptions()) {
            labels.add(option.toString());
        }
        return labels;
    }

    @SuppressWarnings("unchecked")
    private static <T> void selectOption(momentum.components.SegmentedControl<T> control, String text) {
        for (T option : control.getOptions()) {
            if (option.toString().equals(text)) {
                control.setSelected(option, true);
                return;
            }
        }
    }

    private static void selectFirstRow(Container root) {
        JTable table = findOrNull(root, JTable.class, c -> c.isShowing() && c.getRowCount() > 0);
        if (table != null) {
            table.setRowSelectionInterval(0, 0);
        }
    }
}
