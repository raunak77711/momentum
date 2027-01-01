package momentum.components;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.util.List;
import java.util.function.IntConsumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.model.GoalProgress;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Meter list for goals: one row per goal with its name, a meter, its percentage and
 * "x of y milestones". Completed goals use the success colour.
 */
public class GoalProgressList extends JPanel {

    private static final long serialVersionUID = 1L;

    private final int maxRows;
    private final EmptyStatePanel empty;

    public GoalProgressList(int maxRows, EmptyStatePanel empty) {
        this.maxRows = maxRows;
        this.empty = empty;
        setOpaque(false);
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
    }

    /**
     * @param onOpen called with the goal id when a row is clicked (may be null)
     */
    public void setGoals(List<GoalProgress> goals, IntConsumer onOpen) {
        removeAll();
        if (goals.isEmpty()) {
            empty.setAlignmentX(LEFT_ALIGNMENT);
            add(empty);
        }
        int shown = Math.min(goals.size(), maxRows);
        for (int i = 0; i < shown; i++) {
            GoalProgress goal = goals.get(i);
            add(row(goal, onOpen));
            if (i < shown - 1) {
                add(Box.createVerticalStrut(14));
            }
        }
        if (goals.size() > shown) {
            add(Box.createVerticalStrut(12));
            JLabel more = Ui.caption("+ " + (goals.size() - shown) + " more on the Goals screen");
            more.setAlignmentX(LEFT_ALIGNMENT);
            add(more);
        }
        revalidate();
        repaint();
    }

    private JPanel row(GoalProgress goal, IntConsumer onOpen) {
        JPanel row = Ui.transparent(new BorderLayout(0, 6));
        row.setAlignmentX(LEFT_ALIGNMENT);

        JPanel top = Ui.transparent(new BorderLayout(Ui.GAP_M, 0));
        JLabel title = Ui.label(goal.title(), ThemeManager.semibold(13f), Token.TEXT_PRIMARY);
        JLabel percent = Ui.label(goal.percent() + "%", ThemeManager.semibold(13f), Token.TEXT_PRIMARY);
        top.add(title, BorderLayout.CENTER);
        top.add(percent, BorderLayout.EAST);

        ProgressIndicator meter = new ProgressIndicator(6);
        meter.setPercent(goal.percent());
        if (goal.completed()) {
            meter.setFillToken(Token.SUCCESS);
        }

        String milestones = goal.totalMilestones() == 0 ? "No milestones yet"
                : goal.doneMilestones() + " of " + goal.totalMilestones() + " milestones";
        String due = goal.completed() ? "Completed" : "Due " + goal.targetDate().format(DateUtil.SHORT);
        JLabel caption = Ui.caption(milestones + " \u00B7 " + due);

        row.add(top, BorderLayout.NORTH);
        row.add(meter, BorderLayout.CENTER);
        row.add(caption, BorderLayout.SOUTH);
        row.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, 0));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        row.setToolTipText(goal.title() + ": " + goal.percent() + "% \u00B7 " + milestones);
        if (onOpen != null) {
            row.setCursor(java.awt.Cursor.getPredefinedCursor(java.awt.Cursor.HAND_CURSOR));
            row.addMouseListener(new java.awt.event.MouseAdapter() {
                @Override
                public void mouseClicked(java.awt.event.MouseEvent e) {
                    onOpen.accept(goal.goalId());
                }
            });
        }
        return row;
    }
}
