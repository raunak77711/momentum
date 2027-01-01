package momentum.view;

import java.util.function.Consumer;

import momentum.controller.AuthController;
import momentum.model.User;

/** First screen of the application: sign in to the user workspace or create an account. */
public class AuthView extends AuthPage {

    private static final long serialVersionUID = 1L;

    private final LoginView loginView;
    private final RegisterView registerView;

    public AuthView(AuthController auth, String lastUsername, Consumer<User> onAuthenticated,
                    Runnable onShowAdminLogin) {
        super(BrandPanel.forUsers());
        loginView = new LoginView(auth, lastUsername, this::showRegister, onShowAdminLogin, onAuthenticated);
        registerView = new RegisterView(auth, this::showLogin, onAuthenticated);
        addForm(loginView, "login");
        addForm(registerView, "register");
    }

    public void showLogin() {
        showForm(loginView, "login");
    }

    public void showRegister() {
        showForm(registerView, "register");
    }
}
