package momentum.view;

import java.awt.BorderLayout;
import java.nio.file.Path;
import java.util.function.Consumer;

import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextArea;
import javax.swing.JTextField;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.FormField;
import momentum.components.LineIcon.Glyph;
import momentum.components.Ui;
import momentum.controller.AuthController;
import momentum.controller.SettingsController;
import momentum.model.User;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.Validator;

/**
 * One-time set-up of the administrator. It asks for the code that the controller has just
 * written to a file in the data folder: whoever can read it has access to the files of this
 * computer. The administrator chooses the username and password here; none is built in.
 */
public class AdminSetupView extends AuthForm {

    private static final long serialVersionUID = 1L;

    private final transient AuthController auth;
    private final transient SettingsController settings;
    private final JTextArea instructions = Ui.paragraph("", 12.5f, Token.TEXT_SECONDARY);
    private final JTextField codeField = Ui.textField("XXXX-XXXX-XXXX");
    private final JTextField nameField = Ui.textField("e.g. Alex Sharma");
    private final JTextField usernameField = Ui.textField("e.g. admin");
    private final JPasswordField passwordField = Ui.passwordField("At least 8 characters");
    private final JPasswordField confirmField = Ui.passwordField("Type it again");

    public AdminSetupView(AuthController auth, SettingsController settings, Runnable onBack,
                          Consumer<User> onCreated) {
        super("Create administrator", "Creating administrator\u2026", onCreated);
        this.auth = auth;
        this.settings = settings;

        FormField code = addField(Validator.FIELD_SETUP_CODE, "Setup code", codeField, null);
        FormField name = addField(Validator.FIELD_DISPLAY_NAME, "Your name", nameField, null);
        FormField username = addField(Validator.FIELD_USERNAME, "Administrator username", usernameField,
                RegisterView.USERNAME_HINT);
        FormField password = addField(Validator.FIELD_PASSWORD, "Password", passwordField, RegisterView.PASSWORD_HINT);
        FormField confirm = addField(Validator.FIELD_CONFIRM_PASSWORD, "Confirm password", confirmField, null);
        Ui.setLeadingIcon(usernameField, Glyph.USER);
        codeField.addActionListener(e -> nameField.requestFocusInWindow());
        nameField.addActionListener(e -> usernameField.requestFocusInWindow());
        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
        passwordField.addActionListener(e -> confirmField.requestFocusInWindow());
        confirmField.addActionListener(e -> submit());

        JButton open = Ui.secondaryButton("Open data folder", null);
        SettingsView.configureOpenFolder(open, settings);
        JButton back = Ui.secondaryButton("Back to Admin Login", Glyph.CHEVRON_LEFT);
        back.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        back.addActionListener(e -> onBack.run());

        JLabel heading = Ui.label("Set up administrator", ThemeManager.semibold(26f), Token.TEXT_PRIMARY);
        JPanel openRow = Ui.transparent(new BorderLayout());
        openRow.add(open, BorderLayout.WEST);
        add(Ui.column(0, heading, gap(8), instructions, gap(10), openRow, gap(16), code, gap(10), name, gap(10),
                username, gap(10), password, gap(10), confirm, gap(8), getErrorLabel(), gap(14), submitRow(), gap(10),
                fullWidth(back)), BorderLayout.CENTER);
    }

    /** Starts with empty fields and names the file that contains the code. */
    void setCodeFile(Path file) {
        instructions.setText("This is done once on each computer. Momentum has written a one-time code to "
                + file.getFileName() + " in the data folder (" + settings.getDisplayDataLocation()
                + "). Open the file and type the code here.");
        for (JTextField field : new JTextField[] {codeField, nameField, usernameField}) {
            field.setText("");
        }
        clearPasswords();
    }

    @Override
    void focusFirstField() {
        codeField.requestFocusInWindow();
    }

    @Override
    protected void submit() {
        String code = codeField.getText();
        String name = nameField.getText();
        String username = usernameField.getText();
        char[] password = passwordField.getPassword();
        char[] confirmation = confirmField.getPassword();
        send(() -> auth.setUpAdministrator(code, name, username, password, confirmation), password, confirmation);
    }

    @Override
    protected void clearPasswords() {
        passwordField.setText("");
        confirmField.setText("");
    }
}
