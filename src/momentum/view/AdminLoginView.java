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

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.FormField;
import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.Ui;
import momentum.controller.AuthController;
import momentum.model.User;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.Validator;

/** Administrator sign-in. The controller checks the password and the role of the account. */
public class AdminLoginView extends AuthForm {

    private static final long serialVersionUID = 1L;

    private final transient AuthController auth;
    private final JTextField usernameField = Ui.textField("Administrator username");
    private final JPasswordField passwordField = Ui.passwordField("Password");
    private final JPanel setupRow;

    public AdminLoginView(AuthController auth, Runnable onSetup, Runnable onBack, Consumer<User> onSignedIn) {
        super("Sign In", "Signing in\u2026", onSignedIn);
        this.auth = auth;

        Ui.setLeadingIcon(usernameField, Glyph.USER);
        usernameField.addActionListener(e -> passwordField.requestFocusInWindow());
        passwordField.addActionListener(e -> submit());
        FormField username = addField(Validator.FIELD_USERNAME, "Administrator username", usernameField, null);
        FormField password = addField(Validator.FIELD_PASSWORD, "Password", passwordField, null);

        JButton setup = Ui.linkButton("Set up administrator");
        setup.addActionListener(e -> onSetup.run());
        setupRow = Ui.row(FlowLayout.LEFT, 4, Ui.muted("No administrator on this computer yet."), setup);
        setupRow.setBorder(BorderFactory.createEmptyBorder(18, -4, 0, 0));
        setupRow.setVisible(false);

        JButton back = Ui.secondaryButton("Back to User Login", Glyph.CHEVRON_LEFT);
        back.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        back.addActionListener(e -> onBack.run());

        JLabel heading = Ui.label("Admin Console", ThemeManager.semibold(26f), Token.TEXT_PRIMARY);
        heading.setIcon(new LineIcon(Glyph.SHIELD, 26, Token.CHART_EMPHASIS));
        heading.setIconTextGap(10);
        JLabel subtitle = Ui.muted("Sign in with an administrator account of this computer.");
        add(Ui.column(0, heading, gap(6), subtitle, gap(28), username, gap(14), password, gap(10), getErrorLabel(),
                gap(18), submitRow(), gap(10), fullWidth(back), setupRow), BorderLayout.CENTER);
    }

    /** Shows the link to the one-time set-up, only while there is no administrator. */
    void setSetupRequired(boolean required) {
        setupRow.setVisible(required);
    }

    @Override
    void focusFirstField() {
        usernameField.requestFocusInWindow();
    }

    @Override
    protected void submit() {
        String username = usernameField.getText();
        char[] password = passwordField.getPassword();
        send(() -> auth.loginAdmin(username, password), password);
    }

    @Override
    protected void clearPasswords() {
        passwordField.setText("");
    }
}
