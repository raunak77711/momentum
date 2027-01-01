package momentum.controller;

import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.ActionEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.time.Clock;
import java.time.LocalDate;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.InputMap;
import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;
import javax.swing.text.JTextComponent;

import momentum.components.Dialogs;
import momentum.components.LineIcon.Glyph;
import momentum.components.Sidebar;
import momentum.model.DataChangeListener;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Palette;
import momentum.view.AdminAuthView;
import momentum.view.ActivityActions;
import momentum.view.ActivityView;
import momentum.view.AppShell;
import momentum.view.AuthView;
import momentum.view.CategoryView;
import momentum.view.DashboardView;
import momentum.view.GoalView;
import momentum.view.HomeView;
import momentum.view.MainFrame;
import momentum.view.Refreshable;
import momentum.view.SettingsView;

/**
 * Coordinates the application flow: sign-in, building the controllers and screens for
 * the signed-in user, switching pages, keyboard shortcuts, theme changes and log out.
 * It also listens for data changes and refreshes the visible screen, so statistics are
 * always calculated from the current records.
 * <p>
 * There are two ways in: the user sign-in opens the user workspace here, and the separate
 * administrator sign-in opens the Admin Console ({@link AdminNavigationController}).
 */
public class NavigationController {

    public static final String APP_VERSION = "1.1.0";

    /** The pages of the application shell, in sidebar order. */
    public enum Page {
        HOME("Home", Glyph.HOME, KeyEvent.VK_1),
        DASHBOARD("Dashboard", Glyph.DASHBOARD, KeyEvent.VK_2),
        ACTIVITIES("Activities", Glyph.ACTIVITIES, KeyEvent.VK_3),
        GOALS("Goals", Glyph.GOALS, KeyEvent.VK_4),
        CATEGORIES("Categories", Glyph.CATEGORIES, KeyEvent.VK_5),
        SETTINGS("Settings", Glyph.SETTINGS, KeyEvent.VK_COMMA);

        private final String label;
        private final Glyph glyph;
        private final int key;

        Page(String label, Glyph glyph, int key) {
            this.label = label;
            this.glyph = glyph;
            this.key = key;
        }

        public String getLabel() {
            return label;
        }

        String shortcutText() {
            return NavigationController.shortcutText(key);
        }
    }

    private final MainFrame frame;
    private final FileHandler fileHandler;
    private final Clock clock;
    private final AuthController authController;
    private final SettingsController settingsController;

    // ---- state of the signed-in session (null while signed out)
    private User user;
    private Workspace workspace;
    private ActivityController activityController;
    private CategoryController categoryController;
    private GoalController goalController;
    private DashboardController dashboardController;
    private ActivityActions activityActions;
    private AppShell shell;
    private final Map<Page, JComponent> views = new EnumMap<>(Page.class);
    private Page currentPage = Page.HOME;
    private final DataChangeListener dataListener = this::refreshCurrentPage;

    /** The Admin Console while an administrator is signed in, otherwise null. */
    private AdminNavigationController adminConsole;
    /** Builds the screen that is showing now again; needed after a theme change. */
    private Runnable rebuildScreen = this::showAuth;

    public NavigationController(MainFrame frame, FileHandler fileHandler, SettingsController settingsController,
                                Clock clock) {
        this.frame = frame;
        this.fileHandler = fileHandler;
        this.clock = clock;
        this.settingsController = settingsController;
        this.authController = new AuthController(fileHandler, clock);
        // from now on every access to a user's files is checked against the signed-in account
        fileHandler.setAccessPolicy(authController.getAuthorization());
    }

    /** Shows the sign-in screen and the window. */
    public void start() {
        showAuth();
        frame.setVisible(true);
        try {
            LoadReport report = authController.checkUsersFile();
            if (report.hasWarnings()) {
                Dialogs.message(frame, "Some account data was damaged", report.summary(), true);
            }
        } catch (IOException e) {
            Dialogs.message(frame, "Accounts could not be read",
                    "The accounts file could not be read: " + e.getMessage(), true);
        }
    }

    private void showAuth() {
        rebuildScreen = this::showAuth;
        ThemeManager.switchPalette(Palette.USER);
        // "later", because the request comes from a button on the screen that is replaced
        AuthView authView = new AuthView(authController, settingsController.getLastUsername(), this::signIn,
                () -> SwingUtilities.invokeLater(this::showAdminAuth));
        frame.showContent(authView);
        frame.setTitle("Momentum");
        authView.showLogin();
    }

    /** The separate sign-in for administrators. Showing it gives nobody any rights. */
    private void showAdminAuth() {
        rebuildScreen = this::showAdminAuth;
        ThemeManager.switchPalette(Palette.ADMIN);
        AdminAuthView authView = new AdminAuthView(authController, settingsController, this::openAdminConsole,
                () -> SwingUtilities.invokeLater(this::showAuth));
        frame.showContent(authView);
        frame.setTitle("Momentum \u2013 Admin Console");
        authView.showLogin();
    }

    // ================================================================ session

    /** Called after an administrator has signed in or has been set up. */
    private void openAdminConsole(User administrator) {
        adminConsole = new AdminNavigationController(frame, administrator, authController, fileHandler,
                settingsController, clock, this);
        rebuildScreen = adminConsole::buildShell;
        try {
            adminConsole.open();
        } catch (IOException e) {
            logout();
            Dialogs.message(frame, "The data could not be opened", "Momentum could not read the accounts, so the "
                    + "Admin Console was not opened.\n\nReason: " + e.getMessage(), true);
        }
    }

    /** Called by the sign-in and registration forms after a successful check. */
    private void signIn(User signedIn) {
        Workspace loaded;
        try {
            loaded = authController.openWorkspace(signedIn);
        } catch (IOException e) {
            authController.logout();
            Dialogs.message(frame, "Your data could not be opened",
                    "Momentum could not read or prepare your data folder, so you were not signed in.\n\nReason: "
                            + e.getMessage(), true);
            return;
        }
        user = signedIn;
        workspace = loaded;
        try {
            settingsController.setLastUsername(user.getUsername());
        } catch (IOException e) {
            // only a convenience: the app works normally without it
            System.err.println("Last username not saved: " + e.getMessage());
        }
        activityController = new ActivityController(workspace, fileHandler, clock);
        categoryController = new CategoryController(workspace, fileHandler);
        goalController = new GoalController(workspace, fileHandler, clock);
        dashboardController = new DashboardController(workspace, clock);
        activityActions = new ActivityActions(activityController);
        workspace.addChangeListener(dataListener);

        currentPage = Page.HOME;
        rebuildScreen = this::buildShell;
        buildShell();
        frame.setTitle("Momentum \u2013 " + user.getDisplayName());

        LoadReport report = authController.getLastLoadReport();
        if (report != null && report.hasWarnings()) {
            Dialogs.message(frame, "Some records could not be loaded", report.summary()
                    + "\n\nDamaged files were backed up next to the originals.", true);
        }
    }

    /** Creates every screen for the signed-in user (also used after a theme change). */
    private void buildShell() {
        Sidebar sidebar = new Sidebar(key -> navigate(Page.valueOf(key)));
        for (Page page : Page.values()) {
            if (page == Page.SETTINGS) {
                sidebar.addBottomPage(page.name(), page.getLabel(), page.glyph, page.shortcutText());
            } else {
                sidebar.addPage(page.name(), page.getLabel(), page.glyph, page.shortcutText());
            }
        }
        sidebar.setUser(user.getDisplayName(), "@" + user.getUsername(), this::logout);

        views.clear();
        views.put(Page.HOME, new HomeView(dashboardController, activityActions, this));
        views.put(Page.DASHBOARD, new DashboardView(dashboardController, activityController, activityActions, this));
        views.put(Page.ACTIVITIES, new ActivityView(activityController, activityActions));
        views.put(Page.GOALS, new GoalView(goalController, activityActions));
        views.put(Page.CATEGORIES, new CategoryView(categoryController));
        views.put(Page.SETTINGS, new SettingsView(settingsController, activityController, user, this));

        shell = new AppShell(sidebar);
        for (Map.Entry<Page, JComponent> entry : views.entrySet()) {
            shell.addPage(entry.getKey().name(), entry.getValue());
        }
        installShortcuts(shell);
        frame.showContent(shell);
        navigate(currentPage);
    }

    /** Shows a page and refreshes it from the current data. */
    public void navigate(Page page) {
        if (shell == null) {
            return;
        }
        currentPage = page;
        shell.showPage(page.name());
        refreshCurrentPage();
    }

    /** Opens the Goals page with one goal selected (from the Home and Dashboard screens). */
    public void openGoal(int goalId) {
        navigate(Page.GOALS);
        ((GoalView) views.get(Page.GOALS)).selectGoal(goalId);
    }

    /** Opens the Activities page showing the activities completed on one day (from the Dashboard heatmap). */
    public void openCompletedOn(LocalDate date) {
        navigate(Page.ACTIVITIES);
        ((ActivityView) views.get(Page.ACTIVITIES)).showCompletedOn(date);
    }

    private void refreshCurrentPage() {
        JComponent view = views.get(currentPage);
        if (view instanceof Refreshable refreshable) {
            refreshable.refresh();
        }
    }

    /**
     * Ends the session of the user or administrator and forgets everything that was loaded.
     * All data is already saved after every change.
     */
    public void logout() {
        authController.logout();
        adminConsole = null;
        if (workspace != null) {
            workspace.removeChangeListener(dataListener);
        }
        user = null;
        workspace = null;
        activityController = null;
        categoryController = null;
        goalController = null;
        dashboardController = null;
        activityActions = null;
        views.clear();
        shell = null;
        // "later", because the request comes from a button on the screen that is replaced
        SwingUtilities.invokeLater(this::showAuth);
    }

    /** Switches between the light and dark theme and remembers the choice. */
    public void setDarkTheme(boolean dark) {
        if (dark == ThemeManager.isDark()) {
            return;
        }
        try {
            settingsController.setDarkTheme(dark);
        } catch (IOException e) {
            Dialogs.message(frame, "Theme not saved", "The theme was changed for now, but could not be saved: "
                    + e.getMessage(), true);
        }
        // rebuild after the current event, because the request comes from a control on the old screen
        SwingUtilities.invokeLater(() -> {
            ThemeManager.switchTheme(dark);
            rebuildScreen.run();
        });
    }

    // ================================================================ keyboard shortcuts

    private void installShortcuts(JComponent root) {
        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        for (Page page : Page.values()) {
            bind(root, KeyStroke.getKeyStroke(page.key, menuKey), "go" + page.name(), () -> navigate(page));
        }
        bind(root, KeyStroke.getKeyStroke(KeyEvent.VK_N, menuKey), "newActivity", () -> activityActions.create(shell));
        bind(root, KeyStroke.getKeyStroke(KeyEvent.VK_Z, menuKey), "undo", () -> {
            // in a text field Ctrl+Z would be expected to undo typing, so do not undo a record there
            if (!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof JTextComponent)) {
                activityActions.undo(shell);
            }
        });
        bind(root, KeyStroke.getKeyStroke(KeyEvent.VK_F, menuKey), "search", () -> {
            navigate(Page.ACTIVITIES);
            ((ActivityView) views.get(Page.ACTIVITIES)).focusSearch();
        });
    }

    /** Text of a Ctrl shortcut for tooltips, e.g. "Ctrl+3". */
    static String shortcutText(int key) {
        return "Ctrl+" + (key == KeyEvent.VK_COMMA ? "," : KeyEvent.getKeyText(key));
    }

    static void bind(JComponent root, KeyStroke key, String name, Runnable runnable) {
        InputMap inputMap = root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        inputMap.put(key, name);
        root.getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                runnable.run();
            }
        });
    }
}
