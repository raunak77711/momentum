package momentum.view;

import java.awt.BorderLayout;
import java.awt.Cursor;
import java.io.IOException;
import java.nio.file.Path;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.Card;
import momentum.components.Dialogs;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.SegmentedControl;
import momentum.components.Ui;
import momentum.controller.AdminNavigationController;
import momentum.controller.BackupController;
import momentum.controller.NavigationController;
import momentum.controller.RecordManagementController;
import momentum.controller.SettingsController;
import momentum.controller.UserManagementController;
import momentum.util.ThemeManager;

/** System settings: facts about this installation, the theme, and a local backup of the data. */
public class AdminSettingsView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final transient SettingsController settings;
    private final transient UserManagementController users;
    private final transient RecordManagementController records;
    private final transient BackupController backups;
    private final transient AdminNavigationController navigation;
    private final JLabel accountCount = Ui.subheading("0");
    private final JLabel recordCount = Ui.subheading("0");

    public AdminSettingsView(SettingsController settings, UserManagementController users,
                             RecordManagementController records, BackupController backups,
                             AdminNavigationController navigation) {
        super(new BorderLayout());
        this.settings = settings;
        this.users = users;
        this.records = records;
        this.backups = backups;
        this.navigation = navigation;
        setOpaque(false);

        PagePanel page = new PagePanel();
        page.addSection(new PageHeader("System Settings", "This installation of Momentum and its data"), 0);
        page.addSection(SettingsView.limit(installationCard()), Ui.GAP_L);
        page.addSection(SettingsView.limit(appearanceCard()), Ui.GAP_L);
        page.addSection(SettingsView.limit(backupCard()), Ui.GAP_L);
        page.addSection(SettingsView.limit(securityCard()), 0);
        add(page.inScrollPane(), BorderLayout.CENTER);
    }

    // ================================================================ cards

    private JComponent installationCard() {
        JButton open = Ui.secondaryButton("Open folder", null);
        SettingsView.configureOpenFolder(open, settings);
        return Card.titled("Installation", null, Ui.column(Ui.GAP_L,
                SettingsView.settingRow("Application version", "Momentum for this computer",
                        Ui.subheading(NavigationController.APP_VERSION)),
                SettingsView.settingRow("Local storage", settings.getDisplayDataLocation(), open),
                SettingsView.settingRow("Registered accounts", "Users and administrators", accountCount),
                SettingsView.settingRow("Activity records", "In all user accounts", recordCount)));
    }

    private JComponent appearanceCard() {
        SegmentedControl<String> theme = new SegmentedControl<>(List.of("Light", "Dark"));
        theme.setSelected(ThemeManager.isDark() ? "Dark" : "Light");
        theme.getAccessibleContext().setAccessibleName("Theme");
        theme.addSelectionListener(choice -> navigation.setDarkTheme("Dark".equals(choice)));
        return Card.titled("Appearance", null, SettingsView.settingRow("Theme",
                "Applies to Momentum on this computer, for users and administrators.", theme));
    }

    private JComponent backupCard() {
        JButton create = Ui.secondaryButton("Create backup", Glyph.ARCHIVE);
        create.addActionListener(e -> createBackup());
        return Card.titled("Backup", null, SettingsView.settingRow("Copy of all data",
                "Saves accounts, records, settings and the audit log as one zip file in the backups folder next to "
                        + "the data. It contains personal records and password hashes, so keep it private.", create));
    }

    private static JComponent securityCard() {
        return Card.titled("What the sign-in protects", null, Ui.column(Ui.GAP_L,
                SettingsView.settingRow("Inside Momentum", "Users reach only their own records, and only an "
                        + "administrator can open this console. Both rules are checked for every operation.", null),
                SettingsView.settingRow("Outside Momentum", "The data are ordinary files that are not encrypted. "
                        + "Anyone who can open this folder in Windows can read, copy or change them.", null)));
    }

    // ================================================================ actions

    private void createBackup() {
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        try {
            Path file = backups.createBackup();
            Dialogs.message(this, "Backup created", "All data was copied to backups/" + file.getFileName()
                    + " in the data folder and checked by reading it back.\n\nTo restore it, close Momentum and "
                    + "unpack the zip file into the data folder.", false);
        } catch (IOException e) {
            Dialogs.message(this, "Backup not created", "The backup could not be written. The data itself was not "
                    + "changed.\n\nReason: " + e.getMessage(), true);
        } finally {
            setCursor(Cursor.getDefaultCursor());
        }
    }

    @Override
    public void refresh() {
        accountCount.setText(String.valueOf(users.getAccounts().size()));
        recordCount.setText(String.valueOf(records.countRecords()));
    }
}
