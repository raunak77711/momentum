package momentum.controller;

import static momentum.controller.ControllerTestSupport.CLOCK;
import static momentum.controller.ControllerTestSupport.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Goal;
import momentum.model.Milestone;
import momentum.model.Priority;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.ValidationException;

class GoalControllerTest {

    @TempDir
    Path dataDir;

    private Workspace ws;
    private GoalController goals;
    private ActivityController activities;

    @BeforeEach
    void setUp() {
        ws = ControllerTestSupport.workspace("gina");
        FileHandler files = new FileHandler(dataDir);
        goals = new GoalController(ws, files, CLOCK);
        activities = new ActivityController(ws, files, CLOCK);
    }

    private static List<String> titles(Goal goal) {
        List<String> titles = new ArrayList<>();
        for (Milestone m : goal.getMilestones()) {
            titles.add(m.getTitle());
        }
        return titles;
    }

    @Test
    @DisplayName("TC-GOAL-05 Create a goal and validate its target date")
    @TestSpec(input = "'Learn Swing' due in 1 month; empty title; date 'next week'; 11 years ahead",
            expected = "First created; the other three rejected")
    void createGoal() throws IOException {
        Goal goal = goals.createGoal("Learn Swing", "", TODAY.plusMonths(1).toString());
        assertEquals("Learn Swing", goal.getTitle());
        assertThrows(ValidationException.class, () -> goals.createGoal("", "", TODAY.toString()));
        assertThrows(ValidationException.class, () -> goals.createGoal("X", "", "next week"));
        assertThrows(ValidationException.class, () -> goals.createGoal("X", "", TODAY.plusYears(11).toString()));
    }

    @Test
    @DisplayName("TC-GOAL-06 Milestones: add, insert, rename, move, complete and remove, then reload")
    @TestSpec(input = "Add Design, Publish; insert Build at 1; rename, move up twice, complete Design, remove Publish",
            expected = "Correct order, 33% then 50%, and the same after reloading the files")
    void milestones() throws IOException {
        Goal goal = goals.createGoal("Portfolio", "", TODAY.plusMonths(2).toString());
        Milestone a = goals.addMilestone(goal.getId(), "Design", -1);
        Milestone c = goals.addMilestone(goal.getId(), "Publish", -1);
        Milestone b = goals.addMilestone(goal.getId(), "Build", 1);
        assertEquals(List.of("Design", "Build", "Publish"), titles(goal));
        goals.renameMilestone(goal.getId(), b.getId(), "Build pages");
        assertEquals(0, goals.moveMilestone(goal.getId(), b.getId(), -1));
        assertEquals(List.of("Build pages", "Design", "Publish"), titles(goal));
        assertEquals(0, goals.moveMilestone(goal.getId(), b.getId(), -1)); // already first: unchanged
        goals.setMilestoneCompleted(goal.getId(), a.getId(), true);
        assertEquals(33, goal.getProgressPercent());
        goals.removeMilestone(goal.getId(), c.getId());
        assertEquals(50, goal.getProgressPercent());

        Workspace reloaded = new Workspace(ws.getUser());
        new FileHandler(dataDir).loadWorkspace(reloaded, new LoadReport());
        assertEquals(List.of("Build pages", "Design"), titles(reloaded.findGoal(goal.getId())));
        assertTrue(reloaded.findGoal(goal.getId()).getMilestones().get(1).isCompleted());
    }

    @Test
    @DisplayName("TC-GOAL-07 Deleting a goal keeps its activities but unlinks them")
    @TestSpec(input = "Goal with one linked activity; delete the goal",
            expected = "Goal removed; activity kept without a goal")
    void deleteGoalUnlinks() throws IOException {
        Goal goal = goals.createGoal("Fitness", "", TODAY.plusMonths(1).toString());
        Activity run = activities.createActivity(new ActivityForm("Run", "", ws.getCategories().get(1).getId(),
                TODAY.toString(), "30", Priority.LOW, ActivityStatus.COMPLETED, goal.getId()));
        assertEquals(1, goals.getLinkedActivities(goal.getId()).size());
        goals.deleteGoal(goal.getId());
        assertNull(ws.findGoal(goal.getId()));
        assertEquals(Activity.NO_GOAL, ws.findActivity(run.getId()).getGoalId());
    }
}
