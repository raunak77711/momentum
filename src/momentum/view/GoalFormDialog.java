package momentum.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.FlowLayout;
import java.awt.KeyboardFocusManager;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import momentum.components.DateField;
import momentum.components.Dialogs;
import momentum.components.FormField;
import momentum.components.Ui;
import momentum.controller.GoalController;
import momentum.model.Goal;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.ValidationException;
import momentum.util.Validator;

/**
 * Modal form for creating or editing a goal (title, description and target date).
 * Milestones are managed on the Goals screen itself, where their order is visible.
 */
public final class GoalFormDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient GoalController controller;
    private final transient Goal editing;
    private final JTextField titleField = Ui.textField("e.g. Finish the coursework report");
    private final JTextArea descriptionArea = Ui.textArea(3);
    private final DateField targetField;
    private final Map<String, FormField> fields = new HashMap<>();
    private transient Goal result;
    private boolean saved;

    private GoalFormDialog(Component parent, GoalController controller, Goal editing) {
        super(SwingUtilities.getWindowAncestor(parent), editing == null ? "New goal" : "Edit goal",
                Dialog.ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.editing = editing;
        this.targetField = new DateField(controller.today());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        setContentPane(buildContent());
        if (editing != null) {
            titleField.setText(editing.getTitle());
            descriptionArea.setText(editing.getDescription());
            targetField.setDate(editing.getTargetDate());
        } else {
            targetField.setDate(controller.today().plusMonths(1));
        }
        pack();
        setSize(Math.max(500, getWidth()), getHeight());
        setLocationRelativeTo(getOwner());
    }

    /** Returns the new goal, or null if the dialog was cancelled. */
    public static Goal showCreate(Component parent, GoalController controller) {
        GoalFormDialog dialog = new GoalFormDialog(parent, controller, null);
        dialog.setVisible(true);
        return dialog.result;
    }

    /** Returns true if the goal was changed and saved. */
    public static boolean showEdit(Component parent, GoalController controller, Goal goal) {
        GoalFormDialog dialog = new GoalFormDialog(parent, controller, goal);
        dialog.setVisible(true);
        return dialog.saved;
    }

    private JComponent buildContent() {
        JPanel content = new JPanel(new BorderLayout(0, Ui.GAP_XL));
        content.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));
        JLabel heading = Ui.label(editing == null ? "New goal" : "Edit goal", ThemeManager.semibold(20f),
                Token.TEXT_PRIMARY);
        JLabel subtitle = Ui.muted(editing == null ? "Add milestones after saving; progress follows them."
                : "Progress is calculated from the goal's milestones.");
        content.add(Ui.column(4, heading, subtitle), BorderLayout.NORTH);

        descriptionArea.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        descriptionArea.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        FormField title = new FormField("Title", titleField, null);
        FormField description = new FormField("Description (optional)", Ui.textAreaScroll(descriptionArea), null);
        FormField target = new FormField("Target date", targetField, "YYYY-MM-DD, up to 10 years ahead");
        fields.put(Validator.FIELD_NAME, title);
        fields.put(Validator.FIELD_TITLE, title);
        fields.put(Validator.FIELD_DESCRIPTION, description);
        fields.put(Validator.FIELD_TARGET_DATE, target);
        content.add(Ui.column(14, title, description, target), BorderLayout.CENTER);

        JButton cancel = Ui.secondaryButton("Cancel", null);
        JButton save = Ui.primaryButton(editing == null ? "Create goal" : "Save changes", null);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> save());
        titleField.addActionListener(e -> save());
        targetField.getTextField().addActionListener(e -> save());
        content.add(Ui.row(FlowLayout.RIGHT, Ui.GAP_S, cancel, save), BorderLayout.SOUTH);

        JComponent root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "save");
        root.getActionMap().put("cancel", action(this::dispose));
        root.getActionMap().put("save", action(this::save));
        return content;
    }

    private static AbstractAction action(Runnable runnable) {
        return new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(ActionEvent e) {
                runnable.run();
            }
        };
    }

    private void save() {
        fields.values().forEach(FormField::clearError);
        try {
            if (editing == null) {
                result = controller.createGoal(titleField.getText(), descriptionArea.getText(), targetField.getText());
            } else {
                controller.updateGoal(editing.getId(), titleField.getText(), descriptionArea.getText(),
                        targetField.getText());
            }
            saved = true;
            dispose();
        } catch (ValidationException e) {
            FormField field = fields.getOrDefault(e.getField(), fields.get(Validator.FIELD_TITLE));
            field.setError(e.getMessage());
            field.focusInput();
            pack();
        } catch (IllegalArgumentException e) {
            Dialogs.message(this, "Goal not saved", e.getMessage(), true);
        } catch (IOException e) {
            Dialogs.message(this, "Could not save",
                    "Momentum could not write to its data folder, so the goal was not saved.\n\nReason: "
                            + e.getMessage(), true);
        }
    }
}
