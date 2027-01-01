package momentum.view;

import java.io.IOException;
import java.util.function.Consumer;

import momentum.components.Dialogs;
import momentum.controller.AuthController;
import momentum.controller.SettingsController;
import momentum.model.User;
import momentum.util.AuthorizationException;

/**
 * Sign-in screen of the Admin Console. While this computer has no administrator it also
 * leads to the one-time set-up. There is no other way to create an administrator.
 */
public class AdminAuthView extends AuthPage {

    private static final long serialVersionUID = 1L;

    private final transient AuthController auth;
    private final AdminLoginView loginView;
    private final AdminSetupView setupView;

    public AdminAuthView(AuthController auth, SettingsController settings, Consumer<User> onAuthenticated,
                         Runnable onBack) {
        super(BrandPanel.forAdministrators());
        this.auth = auth;
        loginView = new AdminLoginView(auth, this::startSetup, onBack, onAuthenticated);
        setupView = new AdminSetupView(auth, settings, this::cancelSetup, onAuthenticated);
        addForm(loginView, "login");
        addForm(setupView, "setup");
    }

    public void showLogin() {
        loginView.setSetupRequired(isSetupRequired());
        showForm(loginView, "login");
    }

    private boolean isSetupRequired() {
        try {
            return auth.isAdminSetupRequired();
        } catch (IOException e) {
            return false; // the accounts cannot be read; signing in reports the problem
        }
    }

    private void startSetup() {
        try {
            setupView.setCodeFile(auth.beginAdminSetup());
            showForm(setupView, "setup");
        } catch (IOException e) {
            Dialogs.message(this, "Set-up could not start",
                    "The setup code could not be written to the data folder.\n\nReason: " + e.getMessage(), true);
        } catch (AuthorizationException e) {
            Dialogs.message(this, "Set-up is not possible", e.getMessage(), true);
        }
    }

    private void cancelSetup() {
        auth.cancelAdminSetup();
        showLogin();
    }
}
