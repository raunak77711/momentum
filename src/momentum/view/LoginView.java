package momentum.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.FlowLayout;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JSeparator;
import javax.swing.JTextField;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.FormField;
import momentum.components.LineIcon.Glyph;
import momentum.components.Ui;
import momentum.controller.AuthController;
import momentum.model.User;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.Validator;

/**
 * Sign-in form of the user workspace, with links to registration and to the separate
 * administrator sign-in. The "Admin Login" button only opens another form: the rights come
 * from the role of the account that signs in there.
 */
public class LoginView extends AuthForm {

    private static final long serialVersionUID = 1L;

    private final transient AuthController auth;
    private final JTextField usernameField = Ui.textField("Your username");
    private final JPasswordField passwordField = Ui.passwordField("Your password");

    public LoginView(AuthController auth, String lastUsername, Runnable onShowRegister, Runnable onShowAdminLogin,
                     Consumer<User> onSignedIn) {
        super("Sign in", "Signing in\u2026", onSignedIn);
        this.auth = auth;

        Ui.setLeadingIcon(usernameField, Glyph.USER);
        usernameField.setText(lastUsername == null ? "" : lastUsername);
        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
        passwordField.addActionListener(e -> submit());
        FormField username = addField(Validator.FIELD_USERNAME, "Username", usernameField, null);
        FormField password = addField(Validator.FIELD_PASSWORD, "Password", passwordField, null);

        JButton register = Ui.linkButton("Create an account");
        register.addActionListener(e -> onShowRegister.run());
        JPanel switchRow = Ui.row(FlowLayout.LEFT, 4, Ui.muted("New to Momentum?"), register);
        switchRow.setBorder(BorderFactory.createEmptyBorder(0, -4, 0, 0));

        JButton admin = Ui.secondaryButton("Admin Login", Glyph.SHIELD);
        admin.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        admin.setToolTipText("Sign in to the Admin Console with an administrator account");
        admin.addActionListener(e -> onShowAdminLogin.run());

        JLabel heading = Ui.label("Welcome back", ThemeManager.semibold(26f), Token.TEXT_PRIMARY);
        JLabel subtitle = Ui.muted("Sign in to continue building momentum.");
        add(Ui.column(0, heading, gap(6), subtitle, gap(28), username, gap(14), password, gap(10), getErrorLabel(),
                gap(18), submitRow(), gap(18), switchRow, gap(20), new JSeparator(), gap(20), fullWidth(admin)),
                BorderLayout.CENTER);
    }

    /** Puts the cursor in the first empty field. */
    @Override
    void focusFirstField() {
        Component target = usernameField.getText().isEmpty() ? usernameField : passwordField;
        target.requestFocusInWindow();
    }

    @Override
    protected void submit() {
        String username = usernameField.getText();
        char[] password = passwordField.getPassword();
        send(() -> auth.login(username, password), password);
    }

    @Override
    protected void clearPasswords() {
        passwordField.setText("");
    }
}
