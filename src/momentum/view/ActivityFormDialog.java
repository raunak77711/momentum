package momentum.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.time.LocalDate;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.Map;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.DateField;
import momentum.components.Dialogs;
import momentum.components.FormField;
import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.ResponsiveLayout;
import momentum.components.SegmentedControl;
import momentum.components.Ui;
import momentum.controller.ActivityController;
import momentum.controller.ActivityForm;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.Goal;
import momentum.model.Priority;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;
import momentum.util.ValidationException;
import momentum.util.Validator;

/**
 * Modal form for creating or editing an activity. The view only collects the text the
 * user typed; the {@link ActivityController} validates it and either saves the record or
 * throws a {@link ValidationException} naming the field, which is then highlighted here.
 */
public final class ActivityFormDialog extends JDialog {

    private static final long serialVersionUID = 1L;

    private final transient ActivityController controller;
    private final transient Activity editing;

    private final JTextField titleField = Ui.textField("e.g. Revise binary search trees");
    private final JTextArea descriptionArea = Ui.textArea(4);
    private final JComboBox<Choice> categoryBox = new JComboBox<>();
    private final JComboBox<Choice> goalBox = new JComboBox<>();
    private final DateField dateField;
    private final JTextField durationField = Ui.textField("0");
    private final SegmentedControl<Priority> priorityControl = new SegmentedControl<>(Arrays.asList(Priority.values()));
    private final SegmentedControl<ActivityStatus> statusControl =
            new SegmentedControl<>(Arrays.asList(ActivityStatus.values()));
    private final Map<String, FormField> fields = new LinkedHashMap<>();
    private final JLabel generalError = Ui.label(" ", ThemeManager.font(12f), Token.DANGER_TEXT);

    private transient Activity result;

    private ActivityFormDialog(Window owner, ActivityController controller, Activity editing, LocalDate presetDate,
                               int presetCategoryId) {
        super(owner, editing == null ? "New activity" : "Edit activity", Dialog.ModalityType.APPLICATION_MODAL);
        this.controller = controller;
        this.editing = editing;
        this.dateField = new DateField(controller.today());
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        buildChoices();
        setContentPane(buildContent());
        fill(editing, presetDate, presetCategoryId);
        installKeys();
        pack();
        setSize(Math.max(560, getWidth()), getHeight());
        setMinimumSize(getSize());
        setLocationRelativeTo(owner);
    }

    /** Opens the form for a new activity; returns the saved record or null if cancelled. */
    public static Activity showCreate(Component parent, ActivityController controller, LocalDate presetDate,
                                      int presetCategoryId) {
        ActivityFormDialog dialog = new ActivityFormDialog(SwingUtilities.getWindowAncestor(parent), controller,
                null, presetDate, presetCategoryId);
        dialog.setVisible(true);
        return dialog.result;
    }

    /** Opens the form for an existing activity; returns the updated record or null if cancelled. */
    public static Activity showEdit(Component parent, ActivityController controller, Activity activity) {
        ActivityFormDialog dialog = new ActivityFormDialog(SwingUtilities.getWindowAncestor(parent), controller,
                activity, null, 0);
        dialog.setVisible(true);
        return dialog.result;
    }

    // ================================================================ layout

    private void buildChoices() {
        categoryBox.addItem(new Choice(0, "Choose a category"));
        for (Category category : controller.getCategories()) {
            categoryBox.addItem(new Choice(category.getId(), category.getName()));
        }
        goalBox.addItem(new Choice(Activity.NO_GOAL, "No goal"));
        for (Goal goal : controller.getGoals()) {
            goalBox.addItem(new Choice(goal.getId(), goal.getTitle() + (goal.isCompleted() ? " (completed)" : "")));
        }
        categoryBox.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        goalBox.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
    }

    private JComponent buildContent() {
        JPanel content = new JPanel(new BorderLayout(0, Ui.GAP_XL));
        content.setBorder(BorderFactory.createEmptyBorder(24, 28, 22, 28));

        JLabel heading = Ui.label(editing == null ? "New activity" : "Edit activity", ThemeManager.semibold(20f),
                Token.TEXT_PRIMARY);
        String owner = controller.getOwnerLabel(); // null in the user workspace
        JLabel subtitle = Ui.muted(editing == null
                ? owner == null ? "Record something you did or plan to do." : "This record will belong to " + owner + "."
                : "Activity #" + editing.getId() + (owner == null ? "" : " of " + owner)
                        + " \u00B7 changes can be undone.");
        content.add(Ui.column(4, heading, subtitle), BorderLayout.NORTH);

        // Tab moves to the next field instead of typing a tab character
        descriptionArea.setFocusTraversalKeys(KeyboardFocusManager.FORWARD_TRAVERSAL_KEYS, null);
        descriptionArea.setFocusTraversalKeys(KeyboardFocusManager.BACKWARD_TRAVERSAL_KEYS, null);
        JScrollPane descriptionScroll = Ui.textAreaScroll(descriptionArea);

        JLabel minutes = Ui.caption("minutes");
        minutes.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 10));
        durationField.putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, minutes);
        durationField.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON,
                new LineIcon(Glyph.CLOCK, 16, Token.TEXT_SECONDARY));

        FormField title = field(Validator.FIELD_TITLE, new FormField("Title", titleField, null));
        FormField description = field(Validator.FIELD_DESCRIPTION,
                new FormField("Description (optional)", descriptionScroll, null));
        FormField category = field(Validator.FIELD_CATEGORY, new FormField("Category", categoryBox, null));
        FormField goal = field(Validator.FIELD_GOAL, new FormField("Goal (optional)", goalBox, null));
        FormField date = field(Validator.FIELD_DATE, new FormField("Date", dateField, "YYYY-MM-DD"));
        FormField duration = field(Validator.FIELD_DURATION,
                new FormField("Duration", durationField, "Whole minutes, 0 to " + Validator.MAX_DURATION_MINUTES));
        FormField priority = field("priority", new FormField("Priority", priorityControl, null));
        FormField status = field("status", new FormField("Status", statusControl, null));

        JPanel body = new JPanel();
        body.setOpaque(false);
        body.setLayout(new javax.swing.BoxLayout(body, javax.swing.BoxLayout.Y_AXIS));
        addRow(body, title);
        addRow(body, description);
        addRow(body, pair(category, goal));
        addRow(body, pair(date, duration));
        addRow(body, pair(priority, status));
        generalError.setVisible(false);
        addRow(body, generalError);
        content.add(body, BorderLayout.CENTER);

        JButton cancel = Ui.secondaryButton("Cancel", null);
        JButton save = Ui.primaryButton(editing == null ? "Add activity" : "Save changes", null);
        cancel.addActionListener(e -> dispose());
        save.addActionListener(e -> save());
        getRootPane().setDefaultButton(null); // Enter in the description must not submit the form
        JPanel footer = Ui.transparent(new BorderLayout());
        footer.add(Ui.caption("Ctrl+Enter to save \u00B7 Esc to cancel"), BorderLayout.WEST);
        footer.add(Ui.row(java.awt.FlowLayout.RIGHT, Ui.GAP_S, cancel, save), BorderLayout.EAST);
        content.add(footer, BorderLayout.SOUTH);
        return content;
    }

    private FormField field(String key, FormField field) {
        fields.put(key, field);
        return field;
    }

    private static JPanel pair(JComponent left, JComponent right) {
        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 0, 1, 1));
        row.setOpaque(false);
        row.add(left);
        row.add(right);
        return row;
    }

    private static void addRow(JPanel body, JComponent row) {
        row.setAlignmentX(Component.LEFT_ALIGNMENT);
        body.add(row);
        body.add(javax.swing.Box.createVerticalStrut(14));
    }

    private void fill(Activity activity, LocalDate presetDate, int presetCategoryId) {
        if (activity == null) {
            dateField.setDate(presetDate != null ? presetDate : controller.today());
            durationField.setText("30");
            priorityControl.setSelected(Priority.MEDIUM);
            statusControl.setSelected(ActivityStatus.PLANNED);
            select(categoryBox, presetCategoryId);
            return;
        }
        titleField.setText(activity.getTitle());
        descriptionArea.setText(activity.getDescription());
        descriptionArea.setCaretPosition(0);
        select(categoryBox, activity.getCategoryId());
        select(goalBox, activity.getGoalId());
        dateField.setDate(activity.getDate());
        durationField.setText(String.valueOf(activity.getDurationMinutes()));
        priorityControl.setSelected(activity.getPriority());
        statusControl.setSelected(activity.getStatus());
    }

    private static void select(JComboBox<Choice> box, int id) {
        for (int i = 0; i < box.getItemCount(); i++) {
            if (box.getItemAt(i).id() == id) {
                box.setSelectedIndex(i);
                return;
            }
        }
        box.setSelectedIndex(0);
    }

    private void installKeys() {
        JComponent root = getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "cancel");
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW)
                .put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.CTRL_DOWN_MASK), "save");
        root.getActionMap().put("cancel", action(this::dispose));
        root.getActionMap().put("save", action(this::save));
        // Enter in a single-line field also saves
        titleField.addActionListener(e -> save());
        durationField.addActionListener(e -> save());
        dateField.getTextField().addActionListener(e -> save());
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

    // ================================================================ saving

    private ActivityForm readForm() {
        Choice category = (Choice) categoryBox.getSelectedItem();
        Choice goal = (Choice) goalBox.getSelectedItem();
        return new ActivityForm(titleField.getText(), descriptionArea.getText(),
                category == null ? 0 : category.id(), dateField.getText(), durationField.getText(),
                priorityControl.getSelected(), statusControl.getSelected(), goal == null ? 0 : goal.id());
    }

    private void save() {
        for (FormField field : fields.values()) {
            field.clearError();
        }
        generalError.setVisible(false);
        try {
            ActivityForm form = readForm();
            result = editing == null ? controller.createActivity(form) : controller.updateActivity(editing.getId(), form);
            dispose();
        } catch (ValidationException e) {
            FormField field = fields.get(e.getField());
            if (field != null) {
                field.setError(e.getMessage());
                field.focusInput();
            } else {
                showGeneralError(e.getMessage());
            }
            pack();
        } catch (IllegalArgumentException e) {
            showGeneralError(e.getMessage());
        } catch (IOException e) {
            Dialogs.message(this, "Could not save",
                    "Momentum could not write to its data folder, so the activity was not saved.\n\n"
                            + "Reason: " + e.getMessage(), true);
        }
    }

    private void showGeneralError(String message) {
        generalError.setText(message);
        generalError.setIcon(new LineIcon(Glyph.ALERT, 14, Token.DANGER_TEXT));
        generalError.setVisible(true);
        pack();
    }
}
