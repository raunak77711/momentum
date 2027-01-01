package momentum.components;

import java.awt.BorderLayout;
import java.awt.Component;

import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * A labelled form input with an optional hint and an inline error message underneath.
 * {@link #setError(String)} also gives the input FlatLaf's red error outline, so the user
 * sees at once which field needs attention.
 */
public class FormField extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JComponent input;
    private final JLabel hintLabel;
    private final JLabel errorLabel;

    public FormField(String label, JComponent input, String hint) {
        this.input = input;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));

        JLabel title = Ui.label(label, ThemeManager.semibold(12.5f), Token.TEXT_PRIMARY);
        title.setLabelFor(input instanceof DateField ? ((DateField) input).getTextField() : input);
        hintLabel = Ui.caption(hint == null ? "" : hint);
        hintLabel.setVisible(hint != null);
        errorLabel = Ui.label("", ThemeManager.font(12f), Token.DANGER_TEXT);
        errorLabel.setIcon(new LineIcon(Glyph.ALERT, 14, Token.DANGER_TEXT));
        errorLabel.setIconTextGap(6);
        errorLabel.setVisible(false);

        JPanel inputHolder = new JPanel(new BorderLayout());
        inputHolder.setOpaque(false);
        inputHolder.add(input, BorderLayout.CENTER);

        add(left(title));
        add(Box.createVerticalStrut(6));
        add(left(inputHolder));
        add(Box.createVerticalStrut(4));
        add(left(hintLabel));
        add(left(errorLabel));
    }

    private static JComponent left(JComponent component) {
        component.setAlignmentX(Component.LEFT_ALIGNMENT);
        return component;
    }

    public JComponent getInput() {
        return input;
    }

    /** Shows the message under the field (null or empty clears it). */
    public void setError(String message) {
        boolean show = message != null && !message.isEmpty();
        errorLabel.setText(show ? "<html>" + escape(message) + "</html>" : "");
        errorLabel.setVisible(show);
        hintLabel.setVisible(!show && !hintLabel.getText().isEmpty());
        JComponent target = input instanceof DateField ? ((DateField) input).getTextField() : input;
        if (input instanceof javax.swing.JScrollPane) {
            target = (JComponent) ((javax.swing.JScrollPane) input).getViewport().getView();
            input.putClientProperty(FlatClientProperties.OUTLINE, show ? FlatClientProperties.OUTLINE_ERROR : null);
        }
        target.putClientProperty(FlatClientProperties.OUTLINE, show ? FlatClientProperties.OUTLINE_ERROR : null);
        revalidate();
        repaint();
    }

    public void clearError() {
        setError(null);
    }

    /** Moves keyboard focus into the input (used to jump to the first invalid field). */
    public void focusInput() {
        JComponent target = input instanceof DateField ? ((DateField) input).getTextField() : input;
        if (input instanceof javax.swing.JScrollPane) {
            target = (JComponent) ((javax.swing.JScrollPane) input).getViewport().getView();
        }
        target.requestFocusInWindow();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
