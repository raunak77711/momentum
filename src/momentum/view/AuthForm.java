package momentum.view;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.io.IOException;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
import java.util.concurrent.ExecutionException;
import java.util.function.Consumer;

import javax.swing.Box;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.SwingWorker;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.FormField;
import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.Ui;
import momentum.model.User;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.ValidationException;

/**
 * What the four sign-in and registration forms have in common: the main button, the place for
 * errors and the background work. Hashing a password takes a moment on purpose (PBKDF2 with
 * many iterations), so it runs in a SwingWorker and the window stays responsive.
 */
abstract class AuthForm extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int WIDTH = 360;

    /** The controller call; it may take a while and must not touch Swing components. */
    @FunctionalInterface
    protected interface Request {
        User send() throws IOException;
    }

    private final transient Consumer<User> onSignedIn;
    private final Map<String, FormField> fields = new HashMap<>();
    private final JLabel errorLabel = Ui.label(" ", ThemeManager.font(12.5f), Token.DANGER_TEXT);
    private final JButton submitButton;
    private final String submitText;
    private final String busyText;

    protected AuthForm(String submitText, String busyText, Consumer<User> onSignedIn) {
        super(new BorderLayout());
        this.onSignedIn = onSignedIn;
        this.submitText = submitText;
        this.busyText = busyText;
        setOpaque(false);
        submitButton = Ui.primaryButton(submitText, null);
        submitButton.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 40);
        submitButton.addActionListener(e -> submit());
        errorLabel.setIcon(new LineIcon(Glyph.ALERT, 15, Token.DANGER_TEXT));
        errorLabel.setIconTextGap(8);
        errorLabel.setVisible(false);
    }

    /** Reads the fields and calls {@link #send}. */
    protected abstract void submit();

    /** Puts the cursor where the user will start typing. */
    abstract void focusFirstField();

    /** Empties the password fields after success, so nothing stays behind on a hidden screen. */
    protected abstract void clearPasswords();

    // ---------------------------------------------------------------- layout helpers

    /** Adds a labelled input whose errors carry the given field name from Validator. */
    protected FormField addField(String key, String label, JComponent input, String hint) {
        FormField field = new FormField(label, input, hint);
        fields.put(key, field);
        return field;
    }

    protected JLabel getErrorLabel() {
        return errorLabel;
    }

    /** The main button across the full width of the form. */
    protected JComponent submitRow() {
        return fullWidth(submitButton);
    }

    protected static JComponent fullWidth(JButton button) {
        JPanel row = Ui.transparent(new BorderLayout());
        row.add(button, BorderLayout.CENTER);
        return row;
    }

    protected static JComponent gap(int height) {
        return (JComponent) Box.createVerticalStrut(height);
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(WIDTH, super.getPreferredSize().height);
    }

    // ---------------------------------------------------------------- background work

    /**
     * Sends the request in the background, then continues to the workspace or shows the error.
     *
     * @param passwords overwritten with zeros when the request is finished
     */
    protected void send(Request request, char[]... passwords) {
        fields.values().forEach(FormField::clearError);
        errorLabel.setVisible(false);
        setBusy(true);
        new SwingWorker<User, Void>() {
            @Override
            protected User doInBackground() throws IOException {
                return request.send();
            }

            @Override
            protected void done() {
                for (char[] password : passwords) {
                    Arrays.fill(password, '\0');
                }
                setBusy(false);
                try {
                    User user = get();
                    clearPasswords();
                    onSignedIn.accept(user);
                } catch (ExecutionException e) {
                    showError(e.getCause());
                } catch (InterruptedException e) {
                    Thread.currentThread().interrupt();
                }
            }
        }.execute();
    }

    private void showError(Throwable cause) {
        if (cause instanceof ValidationException validation && fields.containsKey(validation.getField())) {
            FormField field = fields.get(validation.getField());
            field.setError(validation.getMessage());
            field.focusInput();
        } else if (cause instanceof IOException) {
            showBanner("The account files could not be read or saved: " + cause.getMessage());
        } else {
            showBanner(cause.getMessage() == null ? "This did not work. Try again." : cause.getMessage());
        }
        revalidate();
    }

    private void showBanner(String message) {
        errorLabel.setText("<html>" + message.replace("&", "&amp;").replace("<", "&lt;") + "</html>");
        errorLabel.setVisible(true);
    }

    private void setBusy(boolean busy) {
        submitButton.setEnabled(!busy);
        submitButton.setText(busy ? busyText : submitText);
        for (FormField field : fields.values()) {
            field.getInput().setEnabled(!busy);
        }
    }
}
