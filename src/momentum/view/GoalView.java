package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Component;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.time.temporal.ChronoUnit;
import java.util.List;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.DefaultListModel;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;
import javax.swing.ListCellRenderer;
import javax.swing.ListSelectionModel;

import momentum.components.Card;
import momentum.components.Dialogs;
import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.components.ProgressIndicator;
import momentum.components.ResponsiveLayout;
import momentum.components.StatusBadge;
import momentum.components.Toast;
import momentum.components.Toast.Kind;
import momentum.components.Ui;
import momentum.controller.GoalController;
import momentum.model.Activity;
import momentum.model.Goal;
import momentum.model.Milestone;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Goals screen. The left list shows every goal with its progress; the right panel shows
 * the selected goal with its ordered milestones (stored in a LinkedList) and the
 * activities linked to it. Milestones can be added after the selected one, renamed,
 * removed, moved up or down and ticked off; progress updates immediately.
 */
public class GoalView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final transient GoalController controller;
    private final transient ActivityActions actions;

    private final PageHeader header = new PageHeader("Goals", " ");
    private final DefaultListModel<Goal> goalModel = new DefaultListModel<>();
    private final JList<Goal> goalList = new JList<>(goalModel);
    private final CardLayout leftCards = new CardLayout();
    private final JPanel leftHolder = new JPanel(leftCards);
    private final CardLayout rightCards = new CardLayout();
    private final JPanel rightHolder = new JPanel(rightCards);

    // selected goal details
    private final JLabel goalTitle = Ui.label(" ", ThemeManager.semibold(18f), Token.TEXT_PRIMARY);
    private final JLabel goalDue = Ui.muted(" ");
    private final JTextArea goalDescription = Ui.paragraph("", 13f, Token.TEXT_SECONDARY);
    private final JLabel progressValue = Ui.label("0%", ThemeManager.semibold(26f), Token.TEXT_PRIMARY);
    private final JLabel progressCaption = Ui.muted(" ");
    private final ProgressIndicator progressMeter = new ProgressIndicator(8);

    private final DefaultListModel<Milestone> milestoneModel = new DefaultListModel<>();
    private final JList<Milestone> milestoneList = new JList<>(milestoneModel);
    private final CardLayout milestoneCards = new CardLayout();
    private final JPanel milestoneHolder = new JPanel(milestoneCards);
    private final JButton addMilestone = Ui.secondaryButton("Add", Glyph.PLUS);
    private final JButton toggleMilestone = Ui.iconButton(Glyph.CHECK, "Mark done / not done (Space)");
    private final JButton renameMilestone = Ui.iconButton(Glyph.EDIT, "Rename (F2)");
    private final JButton moveUp = Ui.iconButton(Glyph.ARROW_UP, "Move up (Alt+Up)");
    private final JButton moveDown = Ui.iconButton(Glyph.ARROW_DOWN, "Move down (Alt+Down)");
    private final JButton removeMilestone = Ui.iconButton(Glyph.TRASH, "Remove (Delete)");
    private final JPanel linkedList = new JPanel();
    private final JLabel linkedCount = Ui.caption("");

    private boolean updating;

    public GoalView(GoalController controller, ActivityActions actions) {
        super(new BorderLayout());
        this.controller = controller;
        this.actions = actions;
        setOpaque(false);

        JButton newGoal = Ui.primaryButton("New goal", Glyph.PLUS);
        newGoal.addActionListener(e -> createGoal());
        header.addAction(newGoal);

        JPanel row = new JPanel(ResponsiveLayout.columns(Ui.GAP_L, 860, 1, 1.7));
        row.setOpaque(false);
        row.add(goalListCard());
        row.add(detailCard());

        PagePanel page = new PagePanel();
        page.addSection(header, 0);
        page.addSection(row, 0);
        add(page.inScrollPane(), BorderLayout.CENTER);
        installMilestoneKeys();
    }

    // ================================================================ layout

    private JComponent goalListCard() {
        goalList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        goalList.setCellRenderer(new GoalCellRenderer());
        goalList.setOpaque(false);
        goalList.getAccessibleContext().setAccessibleName("Goals");
        goalList.addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !updating) {
                showSelectedGoal();
            }
        });
        JScrollPane scroll = new JScrollPane(goalList);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setOpaque(false);
        scroll.getViewport().setOpaque(false);

        JButton create = Ui.secondaryButton("New goal", Glyph.PLUS);
        create.addActionListener(e -> createGoal());
        leftHolder.setOpaque(false);
        leftHolder.add(scroll, "list");
        leftHolder.add(new EmptyStatePanel(Glyph.FLAG, "No goals yet",
                "A goal gives your activities a direction.", create), "empty");
        leftHolder.setPreferredSize(new Dimension(280, 420));
        Card card = Card.titled("Your goals", null, leftHolder);
        return card;
    }

    private JComponent detailCard() {
        JButton edit = Ui.secondaryButton("Edit", Glyph.EDIT);
        JButton delete = Ui.dangerButton("Delete", Glyph.TRASH);
        edit.addActionListener(e -> editGoal());
        delete.addActionListener(e -> deleteGoal());

        JPanel titleRow = Ui.transparent(new BorderLayout(Ui.GAP_M, 0));
        titleRow.add(Ui.column(4, goalTitle, goalDue), BorderLayout.CENTER);
        titleRow.add(Ui.row(FlowLayout.RIGHT, Ui.GAP_S, edit, delete), BorderLayout.EAST);

        JPanel progress = Ui.transparent(new BorderLayout(0, 8));
        JPanel progressTop = Ui.transparent(new BorderLayout(Ui.GAP_M, 0));
        progressTop.add(progressValue, BorderLayout.WEST);
        JPanel captionHolder = Ui.transparent(new java.awt.GridBagLayout());
        captionHolder.add(progressCaption);
        progressTop.add(captionHolder, BorderLayout.EAST);
        progress.add(progressTop, BorderLayout.NORTH);
        progress.add(progressMeter, BorderLayout.CENTER);

        JPanel top = Ui.column(Ui.GAP_L, titleRow, goalDescription, progress);

        // milestones
        milestoneList.setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        milestoneList.setCellRenderer(new MilestoneCellRenderer());
        milestoneList.setOpaque(false);
        milestoneList.getAccessibleContext().setAccessibleName("Milestones");
        milestoneList.addListSelectionListener(e -> updateMilestoneButtons());
        milestoneList.addMouseListener(new MouseAdapter() {
            @Override
            public void mouseClicked(MouseEvent e) {
                int index = milestoneList.locationToIndex(e.getPoint());
                if (index < 0 || !milestoneList.getCellBounds(index, index).contains(e.getPoint())) {
                    return;
                }
                if (e.getX() < 44) {
                    toggleSelectedMilestone(); // click on the circle ticks it off
                } else if (e.getClickCount() == 2) {
                    renameSelectedMilestone();
                }
            }
        });
        JButton addFirst = Ui.secondaryButton("Add the first milestone", Glyph.PLUS);
        addFirst.addActionListener(e -> addMilestoneAfterSelected());
        milestoneHolder.setOpaque(false);
        milestoneHolder.add(milestoneList, "list");
        EmptyStatePanel noMilestones = new EmptyStatePanel(Glyph.LIST, "No milestones yet",
                "Break the goal into steps. Progress = completed steps \u00F7 all steps.", addFirst);
        noMilestones.setBorder(BorderFactory.createEmptyBorder(12, 0, 12, 0));
        milestoneHolder.add(noMilestones, "empty");

        addMilestone.setToolTipText("Add a milestone after the selected one (Insert)");
        addMilestone.addActionListener(e -> addMilestoneAfterSelected());
        toggleMilestone.addActionListener(e -> toggleSelectedMilestone());
        renameMilestone.addActionListener(e -> renameSelectedMilestone());
        moveUp.addActionListener(e -> moveSelectedMilestone(-1));
        moveDown.addActionListener(e -> moveSelectedMilestone(1));
        removeMilestone.addActionListener(e -> removeSelectedMilestone());
        JPanel milestoneTools = Ui.row(FlowLayout.RIGHT, 2, toggleMilestone, renameMilestone, moveUp, moveDown,
                removeMilestone, Box.createHorizontalStrut(6), addMilestone);
        JPanel milestoneHeader = Ui.transparent(new BorderLayout());
        milestoneHeader.add(Ui.subheading("Milestones"), BorderLayout.WEST);
        milestoneHeader.add(milestoneTools, BorderLayout.EAST);

        JPanel milestones = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        milestones.add(milestoneHeader, BorderLayout.NORTH);
        milestones.add(milestoneHolder, BorderLayout.CENTER);

        // linked activities
        linkedList.setOpaque(false);
        linkedList.setLayout(new BoxLayout(linkedList, BoxLayout.Y_AXIS));
        linkedList.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, -10));
        JPanel linkedHeader = Ui.transparent(new BorderLayout());
        linkedHeader.add(Ui.subheading("Linked activities"), BorderLayout.WEST);
        linkedHeader.add(linkedCount, BorderLayout.EAST);
        JPanel linked = Ui.transparent(new BorderLayout(0, Ui.GAP_S));
        linked.add(linkedHeader, BorderLayout.NORTH);
        linked.add(linkedList, BorderLayout.CENTER);

        JPanel body = Ui.column(Ui.GAP_XL, top, separator(), milestones, separator(), linked);

        Card card = new Card(new BorderLayout(), 24);
        rightHolder.setOpaque(false);
        rightHolder.add(body, "goal");
        rightHolder.add(new EmptyStatePanel(Glyph.GOALS, "Select a goal",
                "Its milestones and linked activities appear here.", null), "empty");
        card.add(rightHolder, BorderLayout.CENTER);
        return card;
    }

    private static JComponent separator() {
        JPanel line = new JPanel() {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(java.awt.Graphics g) {
                g.setColor(ThemeManager.border());
                g.drawLine(0, 0, getWidth(), 0);
            }
        };
        line.setOpaque(false);
        line.setPreferredSize(new Dimension(10, 1));
        line.setMaximumSize(new Dimension(Integer.MAX_VALUE, 1));
        return line;
    }

    private void installMilestoneKeys() {
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_SPACE, 0), "toggle", this::toggleSelectedMilestone);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), "rename", this::renameSelectedMilestone);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0), "remove", this::removeSelectedMilestone);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_INSERT, 0), "add", this::addMilestoneAfterSelected);
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_UP, java.awt.event.InputEvent.ALT_DOWN_MASK), "up",
                () -> moveSelectedMilestone(-1));
        bind(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, java.awt.event.InputEvent.ALT_DOWN_MASK), "down",
                () -> moveSelectedMilestone(1));
    }

    private void bind(KeyStroke key, String name, Runnable runnable) {
        milestoneList.getInputMap(JComponent.WHEN_FOCUSED).put(key, name);
        milestoneList.getActionMap().put(name, new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                runnable.run();
            }
        });
    }

    // ================================================================ goal actions

    private Goal selectedGoal() {
        return goalList.getSelectedValue();
    }

    private void createGoal() {
        Goal goal = GoalFormDialog.showCreate(this, controller);
        if (goal != null) {
            Toast.show(this, "Goal \u201C" + goal.getTitle() + "\u201D created", Kind.SUCCESS);
            selectGoal(goal.getId());
        }
    }

    private void editGoal() {
        Goal goal = selectedGoal();
        if (goal != null && GoalFormDialog.showEdit(this, controller, goal)) {
            Toast.show(this, "Goal saved", Kind.SUCCESS);
        }
    }

    private void deleteGoal() {
        Goal goal = selectedGoal();
        if (goal == null) {
            return;
        }
        int linked = controller.getLinkedActivities(goal.getId()).size();
        String message = "\u201C" + goal.getTitle() + "\u201D and its " + goal.getMilestoneCount()
                + (goal.getMilestoneCount() == 1 ? " milestone" : " milestones") + " will be deleted."
                + (linked > 0 ? " Its " + linked + (linked == 1 ? " linked activity is" : " linked activities are")
                + " kept, but no longer linked to a goal." : "")
                + "\n\nThis cannot be undone.";
        if (!Dialogs.confirm(this, "Delete goal?", message, "Delete goal", true)) {
            return;
        }
        if (run(() -> controller.deleteGoal(goal.getId()))) {
            Toast.show(this, "Goal deleted", Kind.SUCCESS);
        }
    }

    /** Selects a goal by id (used when a goal is opened from Home or Dashboard). */
    public void selectGoal(int goalId) {
        for (int i = 0; i < goalModel.size(); i++) {
            if (goalModel.get(i).getId() == goalId) {
                goalList.setSelectedIndex(i);
                goalList.ensureIndexIsVisible(i);
                return;
            }
        }
    }

    // ================================================================ milestone actions (LinkedList)

    private Milestone selectedMilestone() {
        return milestoneList.getSelectedValue();
    }

    private void addMilestoneAfterSelected() {
        Goal goal = selectedGoal();
        if (goal == null) {
            return;
        }
        int selected = milestoneList.getSelectedIndex();
        int position = selected < 0 ? -1 : selected + 1;
        int newIndex = position < 0 ? goal.getMilestoneCount() : position;
        boolean added = Dialogs.prompt(this, "Add milestone",
                selected < 0 ? "Milestone (added at the end)" : "Milestone (added after step " + (selected + 1) + ")",
                "", "Add", value -> controller.addMilestone(goal.getId(), value, position));
        if (added) {
            selectMilestoneAt(newIndex);
        }
    }

    private void renameSelectedMilestone() {
        Goal goal = selectedGoal();
        Milestone milestone = selectedMilestone();
        if (goal == null || milestone == null) {
            return;
        }
        int index = milestoneList.getSelectedIndex();
        if (Dialogs.prompt(this, "Rename milestone", "Milestone", milestone.getTitle(), "Save",
                value -> controller.renameMilestone(goal.getId(), milestone.getId(), value))) {
            selectMilestoneAt(index);
        }
    }

    private void toggleSelectedMilestone() {
        Goal goal = selectedGoal();
        Milestone milestone = selectedMilestone();
        if (goal == null || milestone == null) {
            return;
        }
        int index = milestoneList.getSelectedIndex();
        boolean wasGoalComplete = goal.isCompleted();
        run(() -> controller.setMilestoneCompleted(goal.getId(), milestone.getId(), !milestone.isCompleted()));
        selectMilestoneAt(index);
        if (!wasGoalComplete && goal.isCompleted()) {
            Toast.show(this, "Goal completed: every milestone is done", Kind.SUCCESS);
        }
    }

    private void moveSelectedMilestone(int direction) {
        Goal goal = selectedGoal();
        Milestone milestone = selectedMilestone();
        if (goal == null || milestone == null) {
            return;
        }
        int[] newIndex = {milestoneList.getSelectedIndex()};
        run(() -> newIndex[0] = controller.moveMilestone(goal.getId(), milestone.getId(), direction));
        selectMilestoneAt(newIndex[0]);
    }

    private void removeSelectedMilestone() {
        Goal goal = selectedGoal();
        Milestone milestone = selectedMilestone();
        if (goal == null || milestone == null) {
            return;
        }
        if (!Dialogs.confirm(this, "Remove milestone?", "\u201C" + milestone.getTitle()
                + "\u201D will be removed from this goal.", "Remove", true)) {
            return;
        }
        int index = milestoneList.getSelectedIndex();
        run(() -> controller.removeMilestone(goal.getId(), milestone.getId()));
        selectMilestoneAt(Math.min(index, milestoneModel.size() - 1));
    }

    private void selectMilestoneAt(int index) {
        if (index >= 0 && index < milestoneModel.size()) {
            milestoneList.setSelectedIndex(index);
            milestoneList.ensureIndexIsVisible(index);
        }
        milestoneList.requestFocusInWindow();
    }

    /** Runs a controller call that may fail, reporting problems in a dialog. Returns true on success. */
    private boolean run(IoAction action) {
        try {
            action.run();
            return true;
        } catch (IllegalArgumentException e) {
            Dialogs.message(this, "Not changed", e.getMessage(), true);
        } catch (IOException e) {
            Dialogs.message(this, "Could not save",
                    "Momentum could not write to its data folder, so the change was not applied.\n\nReason: "
                            + e.getMessage(), true);
        }
        return false;
    }

    @FunctionalInterface
    private interface IoAction {
        void run() throws IOException;
    }

    private void updateMilestoneButtons() {
        int index = milestoneList.getSelectedIndex();
        boolean selected = index >= 0;
        toggleMilestone.setEnabled(selected);
        renameMilestone.setEnabled(selected);
        removeMilestone.setEnabled(selected);
        moveUp.setEnabled(selected && index > 0);
        moveDown.setEnabled(selected && index < milestoneModel.size() - 1);
    }

    // ================================================================ refresh

    @Override
    public void refresh() {
        Goal selected = selectedGoal();
        int selectedId = selected == null ? -1 : selected.getId();
        List<Goal> goals = controller.getGoals();
        int active = 0;
        for (Goal goal : goals) {
            if (!goal.isCompleted()) {
                active++;
            }
        }
        header.setSubtitle(active + " active \u00B7 " + (goals.size() - active)
                + " completed \u00B7 progress comes from completed milestones");

        updating = true;
        goalModel.clear();
        for (Goal goal : goals) {
            goalModel.addElement(goal);
        }
        updating = false;
        leftCards.show(leftHolder, goals.isEmpty() ? "empty" : "list");
        selectGoal(selectedId);
        if (goalList.getSelectedIndex() < 0 && !goals.isEmpty()) {
            goalList.setSelectedIndex(0);
        }
        showSelectedGoal();
    }

    private void showSelectedGoal() {
        Goal goal = selectedGoal();
        if (goal == null) {
            rightCards.show(rightHolder, "empty");
            return;
        }
        rightCards.show(rightHolder, "goal");
        goalTitle.setText(goal.getTitle());
        long days = ChronoUnit.DAYS.between(controller.today(), goal.getTargetDate());
        String due;
        if (goal.isCompleted()) {
            due = "Completed \u00B7 target was " + goal.getTargetDate().format(DateUtil.SHORT);
        } else if (days < 0) {
            due = "Target date " + goal.getTargetDate().format(DateUtil.SHORT) + " has passed";
        } else if (days == 0) {
            due = "Due today";
        } else {
            due = "Due " + goal.getTargetDate().format(DateUtil.SHORT) + " \u00B7 in " + days + (days == 1 ? " day" : " days");
        }
        goalDue.setText(due + (goal.isSample() ? " \u00B7 Sample" : ""));
        goalDescription.setText(goal.getDescription().isBlank() ? "No description." : goal.getDescription());

        int percent = goal.getProgressPercent();
        progressValue.setText(percent + "%");
        progressMeter.setPercent(percent);
        progressMeter.setFillToken(goal.isCompleted() ? Token.SUCCESS : Token.INK);
        progressCaption.setText(goal.getMilestoneCount() == 0 ? "Add milestones to track progress"
                : goal.countCompletedMilestones() + " of " + goal.getMilestoneCount() + " milestones completed");

        int milestoneIndex = milestoneList.getSelectedIndex();
        milestoneModel.clear();
        for (Milestone milestone : goal.getMilestones()) { // traversal of the LinkedList in order
            milestoneModel.addElement(milestone);
        }
        milestoneCards.show(milestoneHolder, milestoneModel.isEmpty() ? "empty" : "list");
        if (milestoneIndex >= 0 && milestoneIndex < milestoneModel.size()) {
            milestoneList.setSelectedIndex(milestoneIndex);
        }
        updateMilestoneButtons();

        linkedList.removeAll();
        List<Activity> linked = controller.getLinkedActivities(goal.getId());
        linkedCount.setText(linked.isEmpty() ? "" : linked.size() + (linked.size() == 1 ? " activity" : " activities"));
        if (linked.isEmpty()) {
            JLabel none = Ui.muted("No activities are linked yet. Choose this goal in an activity's form.");
            none.setBorder(BorderFactory.createEmptyBorder(4, 10, 4, 10));
            linkedList.add(none);
        }
        for (Activity activity : linked) {
            StatusBadge badge = new StatusBadge();
            badge.setStatus(activity.getStatus());
            String caption = activity.getDate().format(DateUtil.SHORT) + " \u00B7 "
                    + DateUtil.formatMinutes(activity.getDurationMinutes());
            ActivityRow row = new ActivityRow(activity.getTitle(), caption, activity.isSample(), badge, null,
                    () -> actions.view(this, activity.getId()));
            row.setAlignmentX(Component.LEFT_ALIGNMENT);
            linkedList.add(row);
        }
        goalList.repaint();
        revalidate();
        repaint();
    }

    // ================================================================ renderers

    /** Goal row: title, progress meter and "x of y milestones · due date". */
    private static final class GoalCellRenderer extends JPanel implements ListCellRenderer<Goal> {
        private static final long serialVersionUID = 1L;
        private final JLabel title = Ui.label(" ", ThemeManager.semibold(13f), Token.TEXT_PRIMARY);
        private final JLabel percent = Ui.label(" ", ThemeManager.semibold(12.5f), Token.TEXT_PRIMARY);
        private final JLabel caption = Ui.caption(" ");
        private final ProgressIndicator meter = new ProgressIndicator(5);
        private boolean selected;

        GoalCellRenderer() {
            super(new BorderLayout(0, 7));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(12, 12, 12, 12));
            JPanel top = Ui.transparent(new BorderLayout(Ui.GAP_S, 0));
            top.add(title, BorderLayout.CENTER);
            top.add(percent, BorderLayout.EAST);
            add(top, BorderLayout.NORTH);
            add(meter, BorderLayout.CENTER);
            add(caption, BorderLayout.SOUTH);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Goal> list, Goal goal, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            selected = isSelected;
            title.setText(goal.getTitle());
            percent.setText(goal.getProgressPercent() + "%");
            meter.setPercent(goal.getProgressPercent());
            meter.setFillToken(goal.isCompleted() ? Token.SUCCESS : Token.INK);
            String milestones = goal.getMilestoneCount() == 0 ? "No milestones"
                    : goal.countCompletedMilestones() + " of " + goal.getMilestoneCount() + " milestones";
            caption.setText(milestones + " \u00B7 " + (goal.isCompleted() ? "Completed"
                    : "Due " + goal.getTargetDate().format(DateUtil.SHORT)));
            getAccessibleContext().setAccessibleName(goal.getTitle() + ", " + goal.getProgressPercent() + "% complete");
            return this;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            if (selected) {
                g2.setColor(ThemeManager.color(Token.SURFACE));
                g2.fillRoundRect(0, 2, getWidth(), getHeight() - 4, 10, 10);
            }
            g2.dispose();
        }
    }

    /** Milestone row: position number, tick circle and title (completed steps in grey). */
    private static final class MilestoneCellRenderer extends JPanel implements ListCellRenderer<Milestone> {
        private static final long serialVersionUID = 1L;
        private final JLabel check = new JLabel();
        private final JLabel title = Ui.body(" ");
        private final JLabel position = Ui.caption(" ");
        private boolean selected;

        MilestoneCellRenderer() {
            super(new BorderLayout(Ui.GAP_M, 0));
            setOpaque(false);
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            add(check, BorderLayout.WEST);
            add(title, BorderLayout.CENTER);
            add(position, BorderLayout.EAST);
        }

        @Override
        public Component getListCellRendererComponent(JList<? extends Milestone> list, Milestone milestone, int index,
                                                      boolean isSelected, boolean cellHasFocus) {
            selected = isSelected;
            boolean done = milestone.isCompleted();
            check.setIcon(new LineIcon(done ? Glyph.CIRCLE_CHECK : Glyph.CIRCLE, 20,
                    done ? Token.SUCCESS : Token.TEXT_TERTIARY, 1.6f));
            title.setText(milestone.getTitle());
            title.setForeground(ThemeManager.color(done ? Token.TEXT_SECONDARY : Token.TEXT_PRIMARY));
            position.setText("Step " + (index + 1));
            getAccessibleContext().setAccessibleName("Step " + (index + 1) + ": " + milestone.getTitle()
                    + (done ? ", done" : ", not done"));
            return this;
        }

        @Override
        protected void paintComponent(java.awt.Graphics g) {
            java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
            g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
            if (selected) {
                g2.setColor(ThemeManager.color(Token.SURFACE));
                g2.fillRoundRect(0, 1, getWidth(), getHeight() - 2, 10, 10);
            }
            g2.dispose();
        }
    }
}
