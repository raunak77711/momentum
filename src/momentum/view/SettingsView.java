package momentum.view;

import java.awt.BorderLayout;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;
import java.io.File;
import java.io.IOException;
import java.util.List;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.BrandLogo;
import momentum.components.Card;
import momentum.components.Dialogs;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.SegmentedControl;
import momentum.components.Toast;
import momentum.components.Toast.Kind;
import momentum.components.Ui;
import momentum.controller.ActivityController;
import momentum.controller.NavigationController;
import momentum.controller.SettingsController;
import momentum.model.User;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Settings: theme, account and log out, demonstration data, data folder, keyboard
 * shortcuts and information about Momentum and the third-party software it uses.
 */
public class SettingsView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;
    private static final int MAX_WIDTH = 760;

    private final transient SettingsController settings;
    private final transient ActivityController activities;
    private final transient NavigationController navigation;
    private final transient User user;

    private final SegmentedControl<String> themeControl = new SegmentedControl<>(List.of("Light", "Dark"));
    private final JLabel sampleText = Ui.muted(" ");
    private final JButton removeSamples = Ui.dangerButton("Remove sample data", Glyph.TRASH);

    public SettingsView(SettingsController settings, ActivityController activities, User user,
                        NavigationController navigation) {
        super(new BorderLayout());
        this.settings = settings;
        this.activities = activities;
        this.user = user;
        this.navigation = navigation;
        setOpaque(false);

        PagePanel page = new PagePanel();
        page.addSection(new PageHeader("Settings", "Preferences for this account and this computer"), 0);
        page.addSection(limit(appearanceCard()), Ui.GAP_L);
        page.addSection(limit(accountCard()), Ui.GAP_L);
        page.addSection(limit(sampleCard()), Ui.GAP_L);
        page.addSection(limit(dataCard()), Ui.GAP_L);
        page.addSection(limit(shortcutsCard()), Ui.GAP_L);
        page.addSection(limit(aboutCard()), 0);
        add(page.inScrollPane(), BorderLayout.CENTER);
    }

    /** Keeps settings cards at a comfortable reading width on large screens. */
    static JComponent limit(JComponent card) {
        JPanel holder = new JPanel(null) {
            private static final long serialVersionUID = 1L;

            @Override
            public Dimension getPreferredSize() {
                return new Dimension(Math.min(MAX_WIDTH, card.getPreferredSize().width), card.getPreferredSize().height);
            }

            @Override
            public void doLayout() {
                card.setBounds(0, 0, Math.min(getWidth(), MAX_WIDTH), getHeight());
            }
        };
        holder.setOpaque(false);
        holder.add(card);
        return holder;
    }

    // ================================================================ cards

    private JComponent appearanceCard() {
        themeControl.setSelected(ThemeManager.isDark() ? "Dark" : "Light");
        themeControl.getAccessibleContext().setAccessibleName("Theme");
        themeControl.addSelectionListener(choice -> navigation.setDarkTheme("Dark".equals(choice)));
        return Card.titled("Appearance", null,
                settingRow("Theme", "Light is the default. Dark mode is easier on the eyes at night.", themeControl));
    }

    private JComponent accountCard() {
        JButton logout = Ui.secondaryButton("Log out", Glyph.LOGOUT);
        logout.addActionListener(e -> navigation.logout());
        JPanel rows = Ui.column(Ui.GAP_L,
                settingRow("Name", user.getDisplayName(), null),
                settingRow("Username", "@" + user.getUsername() + " \u00B7 member since "
                        + user.getCreatedAt().toLocalDate().format(DateUtil.SHORT), null),
                settingRow("Session", "Other users cannot open your records. The administrator of this "
                        + "computer can view and edit them.", logout));
        return Card.titled("Account", null, rows);
    }

    private JComponent sampleCard() {
        removeSamples.addActionListener(e -> removeSampleData());
        JPanel content = Ui.transparent(new BorderLayout(Ui.GAP_L, 0));
        content.add(Ui.column(4, Ui.subheading("Sample records"), sampleText), BorderLayout.CENTER);
        content.add(center(removeSamples), BorderLayout.EAST);
        return Card.titled("Demonstration data", null, content);
    }

    private JComponent dataCard() {
        JButton open = Ui.secondaryButton("Open folder", null);
        configureOpenFolder(open, settings);
        JPanel rows = Ui.column(Ui.GAP_L,
                settingRow("Data folder", settings.getDisplayDataLocation(), open),
                settingRow("Saving", "Every change is saved immediately as UTF-8 CSV files. Passwords are "
                        + "stored only as salted PBKDF2 hashes.", null));
        return Card.titled("Data on this computer", null, rows);
    }

    private JComponent shortcutsCard() {
        String[][] shortcuts = {
                {"Ctrl+1 \u2013 Ctrl+5", "Home, Dashboard, Activities, Goals, Categories"},
                {"Ctrl+,", "Settings"},
                {"Ctrl+N", "New activity"},
                {"Ctrl+Z", "Undo the last activity change (create, edit or delete)"},
                {"Ctrl+F", "Search activities"},
                {"Enter / Delete", "Open or delete the selected row in a table"},
                {"Ctrl+Enter / Esc", "Save or cancel a form"},
                {"Space, F2, Alt+\u2191/\u2193, Insert", "Milestones: tick, rename, move, add"},
        };
        JPanel grid = Ui.transparent(new GridBagLayout());
        for (int i = 0; i < shortcuts.length; i++) {
            GridBagConstraints c = new GridBagConstraints();
            c.gridy = i;
            c.anchor = GridBagConstraints.WEST;
            c.insets = new Insets(0, 0, 10, 24);
            grid.add(Ui.label(shortcuts[i][0], ThemeManager.semibold(12.5f), Token.TEXT_PRIMARY), c);
            c.gridx = 1;
            c.weightx = 1;
            c.insets = new Insets(0, 0, 10, 0);
            grid.add(Ui.muted(shortcuts[i][1]), c);
        }
        return Card.titled("Keyboard shortcuts", null, grid);
    }

    private JComponent aboutCard() {
        BrandLogo logo = new BrandLogo("logo-full", 26, Token.TEXT_PRIMARY);
        JPanel logoRow = Ui.transparent(new BorderLayout());
        logoRow.add(logo, BorderLayout.WEST);
        JComponent text = Ui.column(6,
                logoRow,
                Ui.muted("Version " + NavigationController.APP_VERSION + " \u00B7 Build better days."),
                Ui.paragraph("Small actions. Meaningful progress. Momentum was built as individual coursework "
                        + "for CS5003NI Data Structures and Specialist Programming (BSc Computing, Islington College).",
                        12.5f, Token.TEXT_SECONDARY));
        JComponent credits = Ui.column(4,
                Ui.subheading("Third-party software"),
                Ui.muted("FlatLaf 3.8 look and feel \u2013 Apache License 2.0"),
                Ui.muted("Inter typeface by Rasmus Andersson \u2013 SIL Open Font License 1.1"),
                Ui.muted("JUnit 6 (automated tests only) \u2013 Eclipse Public License 2.0"));
        return Card.titled("About Momentum", null, Ui.column(Ui.GAP_L, text, credits));
    }

    /** Label and description on the left, an optional control on the right. */
    static JComponent settingRow(String title, String description, JComponent control) {
        JPanel row = Ui.transparent(new BorderLayout(Ui.GAP_L, 0));
        JLabel descriptionLabel = Ui.muted("<html>" + escape(description) + "</html>");
        row.add(Ui.column(3, Ui.subheading(title), descriptionLabel), BorderLayout.CENTER);
        if (control != null) {
            row.add(center(control), BorderLayout.EAST);
        }
        return row;
    }

    private static JComponent center(JComponent component) {
        JPanel holder = Ui.transparent(new GridBagLayout());
        holder.add(component);
        holder.setBorder(BorderFactory.createEmptyBorder());
        return holder;
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }

    // ================================================================ actions

    private void removeSampleData() {
        int count = activities.countSampleRecords();
        if (!Dialogs.confirm(this, "Remove sample data?", "The " + count + " records marked \u201CSample\u201D "
                + "(demonstration activities and goals) will be deleted. Your own records are not affected. "
                + "This also clears the undo history and cannot be undone.", "Remove", true)) {
            return;
        }
        try {
            int removed = activities.removeSampleRecords();
            Toast.show(this, removed + " sample records removed", Kind.SUCCESS);
        } catch (IOException e) {
            Dialogs.message(this, "Could not save",
                    "Momentum could not write to its data folder.\n\nReason: " + e.getMessage(), true);
        }
        refresh();
    }

    /** Makes a button open the data folder in the file manager; disabled where that is not supported. */
    static void configureOpenFolder(JButton button, SettingsController settings) {
        button.setEnabled(Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.OPEN));
        button.addActionListener(event -> {
            try {
                Desktop.getDesktop().open(new File(settings.getDataLocation()));
            } catch (IOException | IllegalArgumentException | UnsupportedOperationException e) {
                Dialogs.message(button, "Could not open the folder", "The data folder could not be opened: "
                        + e.getMessage(), true);
            }
        });
    }

    @Override
    public void refresh() {
        int count = activities.countSampleRecords();
        sampleText.setText(count == 0 ? "No sample records left. Everything you see is your own data."
                : "<html>" + count + " demonstration records (activities and goals) are marked \u201CSample\u201D. "
                + "They were added once, when this account was created.</html>");
        removeSamples.setEnabled(count > 0);
    }
}
