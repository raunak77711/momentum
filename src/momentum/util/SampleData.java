package momentum.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;

import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.Goal;
import momentum.model.Milestone;
import momentum.model.Priority;
import momentum.model.Workspace;

/**
 * Starter content for a brand-new account.
 * <p>
 * The six suggested categories are always added. The demonstration records (ten
 * activities and two goals) are ordinary stored records marked {@code sample = true},
 * so the dashboard has real data to calculate from on first use and the "Sample" tag
 * identifies them clearly. They are added once per account: the
 * {@code sampleDataSeeded} flag in meta.properties stops them coming back on the
 * next start, even after the user deletes them.
 */
public final class SampleData {

    public static final String[] DEFAULT_CATEGORIES = {
        "Academics", "Programming", "Research", "Personal Development", "Creative Work", "Fitness"
    };

    private SampleData() {
    }

    /** Adds the suggested categories that do not exist yet. */
    public static void addDefaultCategories(Workspace workspace) {
        for (String name : DEFAULT_CATEGORIES) {
            if (!workspace.isCategoryNameTaken(name)) {
                workspace.addCategory(new Category(workspace.takeNextCategoryId(), name));
            }
        }
    }

    /**
     * Adds the demonstration goals and activities, dated around {@code today}
     * (completed ones never later than today).
     */
    public static void addSampleRecords(Workspace workspace, LocalDate today, LocalDateTime now) {
        LocalDateTime start = now.truncatedTo(ChronoUnit.SECONDS).minusMinutes(30);

        Goal coursework = new Goal(workspace.takeNextGoalId(), "Submit the CS5003NI coursework",
                "Finish the Momentum application, the report and viva preparation.",
                today.plusWeeks(3), start, true);
        addMilestones(workspace, coursework, new String[] {
            "Wireframes and project setup", "CRUD with full validation", "Sorting and searching",
            "Report draft", "Viva practice"}, 2);
        workspace.addGoal(coursework);

        Goal running = new Goal(workspace.takeNextGoalId(), "Run 5 km without stopping",
                "Build up gradually with three short runs a week.", today.plusWeeks(6), start, true);
        addMilestones(workspace, running, new String[] {"Run 2 km", "Run 3 km", "Run 5 km"}, 1);
        workspace.addGoal(running);

        int minute = 0;
        addSample(workspace, "Practice binary search problems", "Five array problems from the revision sheet.",
                "Programming", today.minusDays(12), 40, Priority.MEDIUM, ActivityStatus.COMPLETED,
                coursework, start.plusMinutes(minute++));
        addSample(workspace, "Evening stretch", "Fifteen-minute routine after study.", "Fitness",
                today.minusDays(8), 20, Priority.LOW, ActivityStatus.COMPLETED, null, start.plusMinutes(minute++));
        addSample(workspace, "Morning run", "Easy pace around the neighbourhood.", "Fitness",
                today.minusDays(7), 35, Priority.MEDIUM, ActivityStatus.COMPLETED, running, start.plusMinutes(minute++));
        addSample(workspace, "Literature review notes", "Summarise two papers on spaced repetition.",
                "Research", today.minusDays(4), 45, Priority.MEDIUM, ActivityStatus.COMPLETED, null,
                start.plusMinutes(minute++));
        addSample(workspace, "Implement merge sort", "Recursive version with a stable merge step.",
                "Programming", today.minusDays(2), 60, Priority.HIGH, ActivityStatus.COMPLETED, coursework,
                start.plusMinutes(minute++));
        addSample(workspace, "Data structures revision", "Stacks, queues and linked lists.\nMake flash cards.",
                "Academics", today.minusDays(1), 90, Priority.HIGH, ActivityStatus.COMPLETED, coursework,
                start.plusMinutes(minute++));
        addSample(workspace, "Morning run", "Second run of the week.", "Fitness", today, 30, Priority.MEDIUM,
                ActivityStatus.COMPLETED, running, start.plusMinutes(minute++));
        addSample(workspace, "Sketch app wireframes", "Login, dashboard and activity screens.", "Creative Work",
                today, 50, Priority.MEDIUM, ActivityStatus.IN_PROGRESS, coursework, start.plusMinutes(minute++));
        addSample(workspace, "Read 20 pages", "Atomic habits, chapter 3.", "Personal Development", today, 25,
                Priority.LOW, ActivityStatus.PLANNED, null, start.plusMinutes(minute++));
        addSample(workspace, "Plan next week", "Block study time and two runs.", "Personal Development",
                today.plusDays(1), 15, Priority.LOW, ActivityStatus.PLANNED, null, start.plusMinutes(minute));
    }

    /** Removes every activity and goal marked as sample data; returns how many were removed. */
    public static int removeSampleRecords(Workspace workspace) {
        int removed = 0;
        for (Activity activity : new java.util.ArrayList<>(workspace.getActivities())) {
            if (activity.isSample()) {
                workspace.removeActivity(activity.getId());
                removed++;
            }
        }
        for (Goal goal : new java.util.ArrayList<>(workspace.getGoals())) {
            if (goal.isSample()) {
                workspace.removeGoal(goal);
                removed++;
            }
        }
        // unlink any of the user's own activities from goals that no longer exist
        for (Activity activity : workspace.getActivities()) {
            if (activity.hasGoal() && workspace.findGoal(activity.getGoalId()) == null) {
                activity.setGoalId(Activity.NO_GOAL);
            }
        }
        return removed;
    }

    private static void addMilestones(Workspace workspace, Goal goal, String[] titles, int completedCount) {
        for (int i = 0; i < titles.length; i++) {
            goal.addMilestone(new Milestone(workspace.takeNextMilestoneId(), titles[i], i < completedCount));
        }
    }

    private static void addSample(Workspace workspace, String title, String description, String categoryName,
                                  LocalDate date, int minutes, Priority priority, ActivityStatus status,
                                  Goal goal, LocalDateTime createdAt) {
        Category category = workspace.findCategoryByName(categoryName);
        if (category == null) {
            category = new Category(workspace.takeNextCategoryId(), categoryName);
            workspace.addCategory(category);
        }
        workspace.addActivity(new Activity(workspace.takeNextActivityId(), title, description, category.getId(),
                date, minutes, priority, status, goal == null ? Activity.NO_GOAL : goal.getId(), createdAt, true));
    }
}
