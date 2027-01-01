package momentum.view;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;

import momentum.components.FormField;
import momentum.components.LineIcon.Glyph;
import momentum.components.Ui;
import momentum.controller.AuthController;
import momentum.model.User;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.Validator;

/**
 * Registration form for a new local account, which is always an ordinary user account. The
 * controller validates every field and stores only a salted hash of the password; any rule
 * that is broken is shown under the field it concerns.
 */
public class RegisterView extends AuthForm {

    private static final long serialVersionUID = 1L;
    /** Hints shared with the administrator set-up form, because the same rules apply. */
    static final String USERNAME_HINT = "3\u201320 characters: lowercase letters, numbers, . _ -";
    static final String PASSWORD_HINT = "8\u201364 characters with at least one letter and one number";

    private final transient AuthController auth;
    private final JTextField nameField = Ui.textField("e.g. Alex Sharma");
    private final JTextField usernameField = Ui.textField("e.g. alex");
    private final JPasswordField passwordField = Ui.passwordField("At least 8 characters");
    private final JPasswordField confirmField = Ui.passwordField("Type it again");

    public RegisterView(AuthController auth, Runnable onShowLogin, Consumer<User> onRegistered) {
        super("Create account", "Creating account\u2026", onRegistered);
        this.auth = auth;

        FormField name = addField(Validator.FIELD_DISPLAY_NAME, "Your name", nameField, null);
        FormField username = addField(Validator.FIELD_USERNAME, "Username", usernameField, USERNAME_HINT);
        FormField password = addField(Validator.FIELD_PASSWORD, "Password", passwordField, PASSWORD_HINT);
        FormField confirm = addField(Validator.FIELD_CONFIRM_PASSWORD, "Confirm password", confirmField, null);
        Ui.setLeadingIcon(usernameField, Glyph.USER);
        nameField.addActionListener(e -> usernameField.requestFocusInWindow());
        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
        passwordField.addActionListener(e -> confirmField.requestFocusInWindow());
        confirmField.addActionListener(e -> submit());

        JButton signIn = Ui.linkButton("Sign in");
        signIn.addActionListener(e -> onShowLogin.run());
        JPanel switchRow = Ui.row(FlowLayout.LEFT, 4, Ui.muted("Already have an account?"), signIn);
        switchRow.setBorder(BorderFactory.createEmptyBorder(0, -4, 0, 0));

        JLabel heading = Ui.label("Create your account", ThemeManager.semibold(26f), Token.TEXT_PRIMARY);
        JLabel subtitle = Ui.muted("Your records stay on this computer, in your own account.");
        add(Ui.column(0, heading, gap(6), subtitle, gap(24), name, gap(12), username, gap(12), password, gap(12),
                confirm, gap(8), getErrorLabel(), gap(16), submitRow(), gap(16), switchRow), BorderLayout.CENTER);
    }

    @Override
    void focusFirstField() {
        nameField.requestFocusInWindow();
    }

    @Override
    protected void submit() {
        String name = nameField.getText();
        String username = usernameField.getText();
        char[] password = passwordField.getPassword();
        char[] confirmation = confirmField.getPassword();
        send(() -> auth.register(name, username, password, confirmation), password, confirmation);
    }

    @Override
    protected void clearPasswords() {
        passwordField.setText("");
        confirmField.setText("");
    }
}
