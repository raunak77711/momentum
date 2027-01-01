package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.awt.Insets;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSeparator;
import javax.swing.JTextArea;

import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon.Glyph;
import momentum.components.StatusBadge;
import momentum.components.Ui;
import momentum.controller.ActivityController;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Read-only details of one activity ("Read" in CRUD) with buttons to edit it, delete it
 * or mark it completed. Used in the side panel of the Activities screen and in the
 * "View activity" dialog opened from the Home and Dashboard screens.
 */
public class ActivityDetailsPanel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final transient ActivityController controller;
    private final CardLayout cards = new CardLayout();

    private final StatusBadge statusBadge = new StatusBadge();
    private final StatusBadge priorityBadge = new StatusBadge();
    private final JLabel titleLabel = Ui.label("", ThemeManager.semibold(17f), Token.TEXT_PRIMARY);
    private final JLabel sampleTag = Ui.tag("Sample");
    private final JLabel ownerValue = value();
    private final JLabel categoryValue = value();
    private final JLabel dateValue = value();
    private final JLabel durationValue = value();
    private final JLabel goalValue = value();
    private final JLabel createdValue = value();
    private final JLabel idValue = value();
    private final JTextArea descriptionText = Ui.paragraph("", 13f, Token.TEXT_PRIMARY);
    private final JButton completeButton = Ui.secondaryButton("Mark completed", Glyph.CHECK);
    private final JButton editButton = Ui.secondaryButton("Edit", Glyph.EDIT);
    private final JButton deleteButton = Ui.dangerButton("Delete", Glyph.TRASH);

    private int activityId;
    private Runnable beforeAction = () -> { };

    public ActivityDetailsPanel(ActivityController controller, ActivityActions actions) {
        this.controller = controller;
        setOpaque(false);
        setLayout(cards);
        add(new EmptyStatePanel(Glyph.LIST, "No activity selected",
                "Select a row to see its details.", null), "empty");
        add(buildDetails(), "details");
        cards.show(this, "empty");

        editButton.addActionListener(e -> {
            beforeAction.run();
            actions.edit(this, activityId);
        });
        deleteButton.addActionListener(e -> {
            beforeAction.run();
            actions.delete(this, activityId);
        });
        completeButton.addActionListener(e -> actions.changeStatus(this, activityId, ActivityStatus.COMPLETED));
    }

    /** Code to run before Edit/Delete (the view dialog closes itself first). */
    public void setBeforeAction(Runnable beforeAction) {
        this.beforeAction = beforeAction;
    }

    private static JLabel value() {
        return Ui.label(" ", ThemeManager.font(13f), Token.TEXT_PRIMARY);
    }

    private JComponent buildDetails() {
        JPanel panel = Ui.transparent(new BorderLayout(0, Ui.GAP_L));

        JPanel badges = Ui.row(FlowLayout.LEFT, Ui.GAP_S, statusBadge, priorityBadge, sampleTag);
        ((FlowLayout) badges.getLayout()).setHgap(6);
        badges.setBorder(BorderFactory.createEmptyBorder(0, -6, 0, 0));
        JPanel top = Ui.column(10, badges, titleLabel);

        JPanel facts = Ui.transparent(new GridBagLayout());
        addFact(facts, 0, "Category", categoryValue);
        addFact(facts, 1, "Date", dateValue);
        addFact(facts, 2, "Duration", durationValue);
        addFact(facts, 3, "Goal", goalValue);
        addFact(facts, 4, "Added", createdValue);
        addFact(facts, 5, "Record ID", idValue);
        if (controller.getOwnerLabel() != null) { // only in the Admin Console
            addFact(facts, 6, "Owner", ownerValue);
            ownerValue.setText(controller.getOwnerLabel());
        }

        JLabel descriptionHeading = Ui.label("Description", ThemeManager.semibold(12.5f), Token.TEXT_SECONDARY);
        JPanel description = Ui.transparent(new BorderLayout(0, 6));
        description.add(descriptionHeading, BorderLayout.NORTH);
        description.add(descriptionText, BorderLayout.CENTER);

        JPanel middle = Ui.transparent(new BorderLayout(0, Ui.GAP_L));
        middle.add(separator(), BorderLayout.NORTH);
        JPanel factsAndDescription = Ui.transparent(new BorderLayout(0, Ui.GAP_L));
        factsAndDescription.add(facts, BorderLayout.NORTH);
        factsAndDescription.add(description, BorderLayout.CENTER);
        middle.add(factsAndDescription, BorderLayout.CENTER);

        // "Mark completed" on its own row, Edit and Delete sharing the row below, so all fit narrow panels
        JPanel editDelete = Ui.transparent(new java.awt.GridLayout(1, 2, Ui.GAP_S, 0));
        editDelete.add(editButton);
        editDelete.add(deleteButton);
        JPanel buttons = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        buttons.add(completeButton, BorderLayout.NORTH);
        buttons.add(editDelete, BorderLayout.CENTER);

        panel.add(top, BorderLayout.NORTH);
        panel.add(middle, BorderLayout.CENTER);
        panel.add(buttons, BorderLayout.SOUTH);
        return panel;
    }

    private static JSeparator separator() {
        JSeparator separator = new JSeparator();
        separator.setForeground(ThemeManager.border());
        return separator;
    }

    /** Adds a "label: value" line to a panel with a GridBagLayout. */
    static void addFact(JPanel facts, int row, String label, JLabel valueLabel) {
        GridBagConstraints c = new GridBagConstraints();
        c.gridy = row;
        c.anchor = GridBagConstraints.WEST;
        c.insets = new Insets(0, 0, 9, 16);
        c.gridx = 0;
        JLabel key = Ui.muted(label);
        key.setPreferredSize(new Dimension(78, key.getPreferredSize().height));
        facts.add(key, c);
        c.gridx = 1;
        c.weightx = 1;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(0, 0, 9, 0);
        facts.add(valueLabel, c);
    }

    /** Shows this activity, or the empty message when it is null. */
    public void setActivity(Activity activity) {
        if (activity == null) {
            activityId = 0;
            cards.show(this, "empty");
            return;
        }
        activityId = activity.getId();
        statusBadge.setStatus(activity.getStatus());
        priorityBadge.setPriority(activity.getPriority());
        sampleTag.setVisible(activity.isSample());
        titleLabel.setText(activity.getTitle());
        titleLabel.setToolTipText(activity.getTitle());
        categoryValue.setText(controller.getCategoryName(activity.getCategoryId()));
        String dateText = activity.getDate().format(DateUtil.SHORT);
        if (DateUtil.isNearToday(activity.getDate(), controller.today())) {
            dateText += " \u00B7 " + DateUtil.relativeDay(activity.getDate(), controller.today());
        }
        dateValue.setText(dateText);
        durationValue.setText(DateUtil.formatMinutes(activity.getDurationMinutes()));
        goalValue.setText(activity.hasGoal() ? controller.getGoalTitle(activity.getGoalId()) : "None");
        goalValue.setForeground(ThemeManager.color(activity.hasGoal() ? Token.TEXT_PRIMARY : Token.TEXT_SECONDARY));
        createdValue.setText(activity.getCreatedAt().format(DateUtil.TIMESTAMP));
        idValue.setText("#" + activity.getId());
        boolean hasDescription = !activity.getDescription().isBlank();
        descriptionText.setText(hasDescription ? activity.getDescription() : "No description.");
        descriptionText.setForeground(ThemeManager.color(hasDescription ? Token.TEXT_PRIMARY : Token.TEXT_SECONDARY));
        descriptionText.setCaretPosition(0);
        completeButton.setVisible(!activity.isCompleted());
        cards.show(this, "details");
        revalidate();
        repaint();
    }
}
