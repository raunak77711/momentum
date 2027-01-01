package momentum.controller;

import java.awt.KeyboardFocusManager;
import java.awt.Toolkit;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.time.Clock;
import java.util.EnumMap;
import java.util.Map;

import javax.swing.JComponent;
import javax.swing.KeyStroke;
import javax.swing.text.JTextComponent;

import momentum.components.Dialogs;
import momentum.components.LineIcon.Glyph;
import momentum.components.Sidebar;
import momentum.components.Toast;
import momentum.model.User;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.view.AdminAuditView;
import momentum.view.AdminCategoriesView;
import momentum.view.AdminOverviewView;
import momentum.view.AdminRecordsView;
import momentum.view.AdminSettingsView;
import momentum.view.AdminUsersView;
import momentum.view.AppShell;
import momentum.view.MainFrame;
import momentum.view.Refreshable;

/**
 * The Admin Console of one signed-in administrator: loads the data of all accounts, builds
 * the pages and switches between them. {@link NavigationController} creates it after the
 * administrator has signed in and drops it on log out.
 */
public class AdminNavigationController {

    /** The pages of the Admin Console, in sidebar order. */
    public enum Page {
        OVERVIEW("Overview", Glyph.DASHBOARD, KeyEvent.VK_1),
        USERS("Users", Glyph.USERS, KeyEvent.VK_2),
        RECORDS("Activity Records", Glyph.ACTIVITIES, KeyEvent.VK_3),
        CATEGORIES("Categories", Glyph.CATEGORIES, KeyEvent.VK_4),
        AUDIT("Audit Logs", Glyph.LOG, KeyEvent.VK_5),
        SETTINGS("System Settings", Glyph.SETTINGS, KeyEvent.VK_COMMA);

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
    }

    private final MainFrame frame;
    private final User administrator;
    private final SettingsController settings;
    private final NavigationController application;

    private final AdminData data;
    private final UserManagementController users;
    private final RecordManagementController records;
    private final AdminDashboardController dashboard;
    private final AuditController audit;
    private final BackupController backups;

    private final Map<Page, JComponent> views = new EnumMap<>(Page.class);
    private AppShell shell;
    private Page currentPage = Page.OVERVIEW;

    AdminNavigationController(MainFrame frame, User administrator, AuthController auth, FileHandler fileHandler,
                              SettingsController settings, Clock clock, NavigationController application) {
        this.frame = frame;
        this.administrator = administrator;
        this.settings = settings;
        this.application = application;
        data = new AdminData(auth, fileHandler, clock);
        users = new UserManagementController(data, fileHandler);
        records = new RecordManagementController(data, clock);
        dashboard = new AdminDashboardController(data, users, clock);
        audit = new AuditController(auth);
        backups = new BackupController(data, fileHandler);
        data.addChangeListener(this::refreshCurrentPage);
    }

    /** Reads all accounts and records and shows the Overview. */
    void open() throws IOException {
        LoadReport report = data.loadAll();
        buildShell();
        showWarnings(report);
    }

    /** Creates every page (also used after a theme change). */
    void buildShell() {
        Sidebar sidebar = new Sidebar(key -> navigate(Page.valueOf(key)));
        sidebar.setWorkspaceName("Admin Console");
        for (Page page : Page.values()) {
            String shortcut = NavigationController.shortcutText(page.key);
            if (page == Page.SETTINGS) {
                sidebar.addBottomPage(page.name(), page.getLabel(), page.glyph, shortcut);
            } else {
                sidebar.addPage(page.name(), page.getLabel(), page.glyph, shortcut);
            }
        }
        sidebar.addBottomAction("Logout", Glyph.LOGOUT, application::logout);
        sidebar.setUser(administrator.getDisplayName(), "Administrator \u00B7 @" + administrator.getUsername(), null);

        views.clear();
        views.put(Page.OVERVIEW, new AdminOverviewView(dashboard, data, this));
        views.put(Page.USERS, new AdminUsersView(users));
        views.put(Page.RECORDS, new AdminRecordsView(data, records));
        views.put(Page.CATEGORIES, new AdminCategoriesView(data));
        views.put(Page.AUDIT, new AdminAuditView(audit));
        views.put(Page.SETTINGS, new AdminSettingsView(settings, users, records, backups, this));

        shell = new AppShell(sidebar);
        for (Map.Entry<Page, JComponent> entry : views.entrySet()) {
            shell.addPage(entry.getKey().name(), entry.getValue());
        }
        installShortcuts();
        frame.showContent(shell);
        frame.setTitle("Momentum \u2013 Admin Console");
        navigate(currentPage);
    }

    /** Shows a page and refreshes it from the current data. */
    public void navigate(Page page) {
        currentPage = page;
        shell.showPage(page.name());
        refreshCurrentPage();
    }

    private void refreshCurrentPage() {
        if (views.get(currentPage) instanceof Refreshable refreshable) {
            refreshable.refresh();
        }
    }

    /** Reads all files again, e.g. after a backup was restored. Clears the undo history. */
    public void reload() {
        try {
            LoadReport report = data.loadAll();
            refreshCurrentPage();
            Toast.show(shell, "All files were read again", Toast.Kind.SUCCESS);
            showWarnings(report);
        } catch (IOException e) {
            Dialogs.message(frame, "Data could not be read", "The accounts could not be read again.\n\nReason: "
                    + e.getMessage(), true);
        }
    }

    public void setDarkTheme(boolean dark) {
        application.setDarkTheme(dark);
    }

    private void showWarnings(LoadReport report) {
        if (report.hasWarnings()) {
            Dialogs.message(frame, "Some data could not be loaded", report.summary(), true);
        }
    }

    private void installShortcuts() {
        int menuKey = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        for (Page page : Page.values()) {
            NavigationController.bind(shell, KeyStroke.getKeyStroke(page.key, menuKey), "go" + page.name(),
                    () -> navigate(page));
        }
        NavigationController.bind(shell, KeyStroke.getKeyStroke(KeyEvent.VK_N, menuKey), "newRecord", () -> {
            navigate(Page.RECORDS);
            ((AdminRecordsView) views.get(Page.RECORDS)).createRecord();
        });
        NavigationController.bind(shell, KeyStroke.getKeyStroke(KeyEvent.VK_Z, menuKey), "undo", () -> {
            // in a text field Ctrl+Z would be expected to undo typing, so do not undo a record there
            if (!(KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner() instanceof JTextComponent)) {
                ((AdminRecordsView) views.get(Page.RECORDS)).undo();
            }
        });
        NavigationController.bind(shell, KeyStroke.getKeyStroke(KeyEvent.VK_F, menuKey), "search", this::focusSearch);
    }

    /** Ctrl+F: the search box of this page, or of Activity Records on a page without one. */
    private void focusSearch() {
        if (currentPage == Page.USERS) {
            ((AdminUsersView) views.get(Page.USERS)).focusSearch();
        } else if (currentPage == Page.AUDIT) {
            ((AdminAuditView) views.get(Page.AUDIT)).focusSearch();
        } else {
            navigate(Page.RECORDS);
            ((AdminRecordsView) views.get(Page.RECORDS)).focusSearch();
        }
    }
}
