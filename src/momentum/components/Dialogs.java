package momentum.components;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Window;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Vector;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager.Token;
import momentum.util.ValidationException;

/**
 * Small modal dialogs in the Momentum style: confirmation (with a red button for
 * destructive actions), messages and a one-line text prompt that shows validation errors
 * inline. Esc cancels and Enter confirms in every dialog.
 */
public final class Dialogs {

    /** Work done when a prompt is confirmed; it may reject the input by throwing. */
    @FunctionalInterface
    public interface InputAction {
        void apply(String value) throws IOException;
    }

    private Dialogs() {
    }

    /** Returns true when the user confirms. */
    public static boolean confirm(Component parent, String title, String message, String confirmText,
                                  boolean destructive) {
        boolean[] confirmed = {false};
        JDialog dialog = create(parent, title);
        JButton cancel = Ui.secondaryButton("Cancel", null);
        JButton ok = destructive ? Ui.dangerButton(confirmText, null) : Ui.primaryButton(confirmText, null);
        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            confirmed[0] = true;
            dialog.dispose();
        });
        JComponent body = Ui.paragraph(message, 13f, Token.TEXT_SECONDARY);
        show(dialog, title, destructive ? Glyph.ALERT : Glyph.INFO, body, cancel, ok, ok);
        return confirmed[0];
    }

    /** Informational or error message with a single OK button. */
    public static void message(Component parent, String title, String message, boolean error) {
        showWithOk(parent, title, error ? Glyph.ALERT : Glyph.INFO, Ui.paragraph(message, 13f, Token.TEXT_SECONDARY));
    }

    /** Read-only details, laid out by the caller, with a single OK button. */
    public static void details(Component parent, String title, JComponent body) {
        showWithOk(parent, title, null, body);
    }

    private static void showWithOk(Component parent, String title, Glyph glyph, JComponent body) {
        JDialog dialog = create(parent, title);
        JButton ok = Ui.primaryButton("OK", null);
        ok.addActionListener(e -> dialog.dispose());
        show(dialog, title, glyph, body, null, ok, ok);
    }

    /**
     * Asks for one line of text. The action runs when the user confirms; if it throws a
     * ValidationException the message is shown under the field and the dialog stays open.
     *
     * @return true if the action completed successfully
     */
    public static boolean prompt(Component parent, String title, String label, String initialValue,
                                 String confirmText, InputAction action) {
        return prompt(parent, title, null, label, initialValue, confirmText, false, action);
    }

    /**
     * The same prompt with an explanation above the field (null for none). A destructive prompt
     * has a warning icon and a red button, e.g. for typing a username before deleting an account.
     */
    public static boolean prompt(Component parent, String title, String message, String label, String initialValue,
                                 String confirmText, boolean destructive, InputAction action) {
        boolean[] done = {false};
        JDialog dialog = create(parent, title);
        JTextField field = Ui.textField("");
        field.setText(initialValue == null ? "" : initialValue);
        field.selectAll();
        FormField formField = new FormField(label, field, null);
        JButton cancel = Ui.secondaryButton("Cancel", null);
        JButton ok = destructive ? Ui.dangerButton(confirmText, null) : Ui.primaryButton(confirmText, null);
        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            try {
                action.apply(field.getText());
                done[0] = true;
                dialog.dispose();
            } catch (ValidationException ex) {
                formField.setError(ex.getMessage());
                field.requestFocusInWindow();
            } catch (IllegalArgumentException ex) {
                formField.setError(ex.getMessage());
            } catch (IOException ex) {
                formField.setError("Could not save: " + ex.getMessage());
            }
        });
        field.addActionListener(e -> ok.doClick());
        show(dialog, title, destructive ? Glyph.ALERT : null, withMessage(message, formField), cancel, ok, ok);
        return done[0];
    }

    /** Asks for one of several options; returns null when the user cancels. */
    public static <T> T choose(Component parent, String title, String message, String label, List<T> options,
                               String confirmText) {
        List<T> chosen = new ArrayList<>();
        JDialog dialog = create(parent, title);
        JComboBox<T> box = new JComboBox<>(new Vector<>(options));
        box.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        box.getAccessibleContext().setAccessibleName(label);
        JButton cancel = Ui.secondaryButton("Cancel", null);
        JButton ok = Ui.primaryButton(confirmText, null);
        cancel.addActionListener(e -> dialog.dispose());
        ok.addActionListener(e -> {
            chosen.add(box.getItemAt(box.getSelectedIndex()));
            dialog.dispose();
        });
        show(dialog, title, null, withMessage(message, new FormField(label, box, null)), cancel, ok, ok);
        return chosen.isEmpty() ? null : chosen.get(0);
    }

    private static JComponent withMessage(String message, JComponent field) {
        if (message == null) {
            return field;
        }
        JPanel body = Ui.transparent(new BorderLayout(0, Ui.GAP_L));
        body.add(Ui.paragraph(message, 13f, Token.TEXT_SECONDARY), BorderLayout.CENTER);
        body.add(field, BorderLayout.SOUTH);
        return body;
    }

    // ================================================================ building blocks

    private static JDialog create(Component parent, String title) {
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog dialog = new JDialog(owner, title, java.awt.Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        return dialog;
    }

    private static void show(JDialog dialog, String title, Glyph glyph, JComponent body, JButton cancel,
                             JButton ok, JButton defaultButton) {
        JPanel content = new JPanel(new BorderLayout(0, 18));
        content.setBorder(BorderFactory.createEmptyBorder(22, 24, 20, 24));

        JPanel header = new JPanel(new BorderLayout(12, 0));
        header.setOpaque(false);
        javax.swing.JLabel heading = Ui.heading(title);
        if (glyph != null) {
            heading.setIcon(new LineIcon(glyph, 20, glyph == Glyph.ALERT ? Token.DANGER_TEXT : Token.TEXT_PRIMARY));
            heading.setIconTextGap(10);
        }
        header.add(heading, BorderLayout.CENTER);

        JPanel buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT, 8, 0));
        buttons.setOpaque(false);
        if (cancel != null) {
            buttons.add(cancel);
        }
        buttons.add(ok);

        content.add(header, BorderLayout.NORTH);
        content.add(body, BorderLayout.CENTER);
        content.add(buttons, BorderLayout.SOUTH);
        dialog.setContentPane(content);

        JComponent root = dialog.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        root.getActionMap().put("close", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dialog.dispose();
            }
        });
        dialog.getRootPane().setDefaultButton(defaultButton);

        // a fixed width lets long messages wrap instead of making a very wide window
        content.setPreferredSize(null);
        dialog.pack();
        int width = 420;
        body.setSize(new Dimension(width - 48, Short.MAX_VALUE));
        dialog.pack();
        dialog.setSize(new Dimension(width, dialog.getHeight()));
        dialog.setResizable(false);
        dialog.setLocationRelativeTo(dialog.getOwner());
        dialog.setVisible(true);
    }
}
