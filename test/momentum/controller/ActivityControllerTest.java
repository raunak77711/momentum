package momentum.controller;

import static momentum.controller.ControllerTestSupport.CLOCK;
import static momentum.controller.ControllerTestSupport.TODAY;
import static momentum.controller.ControllerTestSupport.form;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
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
import momentum.controller.ActivityQuery.SearchMode;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.UndoAction;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.SearchUtil.ExactField;
import momentum.util.SearchUtil.PartialField;
import momentum.util.SortUtil.SortField;
import momentum.util.ValidationException;

class ActivityControllerTest {

    @TempDir
    Path dataDir;

    private Workspace ws;
    private FileHandler files;
    private ActivityController controller;
    private int academics;
    private int fitness;

    @BeforeEach
    void setUp() {
        ws = ControllerTestSupport.workspace("alice");
        files = ControllerTestSupport.files(dataDir);
        controller = new ActivityController(ws, files, CLOCK);
        academics = ws.getCategories().get(0).getId();
        fitness = ws.getCategories().get(1).getId();
    }

    private List<Integer> ids(List<Activity> list) {
        List<Integer> ids = new ArrayList<>();
        for (Activity a : list) {
            ids.add(a.getId());
        }
        return ids;
    }

    @Test
    @DisplayName("TC-ACT-01 Create a valid activity: stored, queued as recent and saved to disk")
    @TestSpec(input = "'Revise trees', Academics, today, 45 min, Completed",
            expected = "1 activity, in the recent queue, found again after reloading the files")
    void create() throws IOException {
        Activity created = controller.createActivity(form("Revise trees", academics, TODAY, 45, ActivityStatus.COMPLETED));
        assertEquals(1, ws.getActivityCount());
        assertEquals(List.of(created), controller.getRecentActivities());
        Workspace reloaded = new Workspace(ws.getUser());
        new FileHandler(dataDir).loadWorkspace(reloaded, new LoadReport());
        assertEquals("Revise trees", reloaded.findActivity(created.getId()).getTitle());
    }

    @Test
    @DisplayName("TC-ACT-02 Invalid input is rejected and nothing is stored")
    @TestSpec(input = "Duration 'ten'; empty title; category 0; Completed dated tomorrow",
            expected = "ValidationException each time (field 'duration' first); nothing stored; no undo step")
    void createInvalid() {
        ValidationException e = assertThrows(ValidationException.class,
                () -> controller.createActivity(form("Run", fitness, TODAY.toString(), "ten", ActivityStatus.PLANNED)));
        assertEquals("duration", e.getField());
        assertThrows(ValidationException.class,
                () -> controller.createActivity(form("", fitness, TODAY, 10, ActivityStatus.PLANNED)));
        assertThrows(ValidationException.class,
                () -> controller.createActivity(form("Run", 0, TODAY, 10, ActivityStatus.PLANNED)));
        assertThrows(ValidationException.class,
                () -> controller.createActivity(form("Run", fitness, TODAY.plusDays(1), 10, ActivityStatus.COMPLETED)));
        assertEquals(0, ws.getActivityCount());
        assertFalse(controller.canUndo());
    }

    @Test
    @DisplayName("TC-ACT-03 Update changes the record and can be undone")
    @TestSpec(input = "'Gym' 30 min Planned, updated to 'Gym session' 50 min Completed; undo",
            expected = "Update applied; undo (type UPDATE) restores title, duration and status")
    void updateAndUndo() throws IOException {
        Activity a = controller.createActivity(form("Gym", fitness, TODAY, 30, ActivityStatus.PLANNED));
        controller.updateActivity(a.getId(), form("Gym session", fitness, TODAY, 50, ActivityStatus.COMPLETED));
        assertEquals("Gym session", ws.findActivity(a.getId()).getTitle());
        assertEquals(UndoAction.Type.UPDATE, controller.undo().getType());
        assertEquals("Gym", ws.findActivity(a.getId()).getTitle());
        assertEquals(30, ws.findActivity(a.getId()).getDurationMinutes());
        assertEquals(ActivityStatus.PLANNED, ws.findActivity(a.getId()).getStatus());
    }

    @Test
    @DisplayName("TC-ACT-04 Undo of a delete restores the record at its original position")
    @TestSpec(input = "Create A, B, C; delete B; undo",
            expected = "A, C; then A, B, C")
    void deleteAndUndo() throws IOException {
        Activity a = controller.createActivity(form("A", academics, TODAY, 10, ActivityStatus.PLANNED));
        Activity b = controller.createActivity(form("B", academics, TODAY, 10, ActivityStatus.PLANNED));
        Activity c = controller.createActivity(form("C", academics, TODAY, 10, ActivityStatus.PLANNED));
        controller.deleteActivity(b.getId());
        assertEquals(List.of(a.getId(), c.getId()), ids(ws.getActivities()));
        controller.undo();
        assertEquals(List.of(a.getId(), b.getId(), c.getId()), ids(ws.getActivities()));
    }

    @Test
    @DisplayName("TC-ACT-05 Several undos in a row walk back create, update and delete")
    @TestSpec(input = "Create, update and delete one record; undo four times",
            expected = "Undo depth 3; DELETE, UPDATE, CREATE undone in turn; fourth undo returns null; queue empty")
    void repeatedUndo() throws IOException {
        Activity a = controller.createActivity(form("Plan", academics, TODAY, 10, ActivityStatus.PLANNED)); // 1
        controller.updateActivity(a.getId(), form("Plan week", academics, TODAY, 15, ActivityStatus.PLANNED)); // 2
        controller.deleteActivity(a.getId());                                                                  // 3
        assertEquals(3, controller.getUndoDepth());
        assertEquals(UndoAction.Type.DELETE, controller.undo().getType());
        assertEquals("Plan week", ws.findActivity(a.getId()).getTitle());
        assertEquals(UndoAction.Type.UPDATE, controller.undo().getType());
        assertEquals("Plan", ws.findActivity(a.getId()).getTitle());
        assertEquals(UndoAction.Type.CREATE, controller.undo().getType());
        assertNull(ws.findActivity(a.getId()));
        assertNull(controller.undo());
        assertEquals(0, ws.getRecentActivities().size());
    }

    @Test
    @DisplayName("TC-ACT-06 Undo keeps the recent queue, and the saved files, consistent")
    @TestSpec(input = "Create 6 activities; undo the last one",
            expected = "Queue of 5 without Task 1; after undo Task 1 is back; saved files agree")
    void undoKeepsQueueAndFiles() throws IOException {
        List<Activity> created = new ArrayList<>();
        for (int i = 1; i <= 6; i++) {
            created.add(controller.createActivity(form("Task " + i, academics, TODAY, 10, ActivityStatus.PLANNED)));
        }
        assertEquals(5, controller.getRecentActivities().size());
        assertFalse(controller.getRecentActivities().contains(created.get(0)));   // oldest evicted
        controller.undo();                                                        // undo creation of Task 6
        assertTrue(controller.getRecentActivities().contains(created.get(0)));    // Task 1 back in the queue
        Workspace reloaded = new Workspace(ws.getUser());
        new FileHandler(dataDir).loadWorkspace(reloaded, new LoadReport());
        assertEquals(5, reloaded.getActivityCount());
        assertEquals(ids(controller.getRecentActivities()), ids(reloaded.getRecentActivities().newestFirst()));
    }

    @Test
    @DisplayName("TC-ACT-07 Undo of a delete re-creates a category that was deleted meanwhile")
    @TestSpec(input = "Create and delete 'Swim' (Fitness); delete Fitness; undo",
            expected = "Swim restored and a 'Fitness' category re-created")
    void undoRestoresCategory() throws IOException {
        Activity a = controller.createActivity(form("Swim", fitness, TODAY, 40, ActivityStatus.COMPLETED));
        controller.deleteActivity(a.getId());
        new CategoryController(ws, files).deleteCategory(fitness);
        assertNull(ws.findCategory(fitness));
        controller.undo();
        Category restored = ws.findCategory(ws.findActivity(a.getId()).getCategoryId());
        assertNotNull(restored);
        assertEquals("Fitness", restored.getName());
    }

    @Test
    @DisplayName("TC-ACT-08 Query: filter by category and status, then sort descending")
    @TestSpec(input = "3 activities; filter Fitness + Completed; sort by duration, descending",
            expected = "Swim, Run; no search algorithm reported")
    void queryFilterAndSort() throws IOException {
        controller.createActivity(form("Run", fitness, TODAY.minusDays(2), 30, ActivityStatus.COMPLETED));
        controller.createActivity(form("Read", academics, TODAY, 60, ActivityStatus.PLANNED));
        controller.createActivity(form("Swim", fitness, TODAY.minusDays(1), 45, ActivityStatus.COMPLETED));
        QueryResult<Activity> result = controller.query(new ActivityQuery("", SearchMode.PARTIAL, ExactField.TITLE,
                PartialField.ALL, fitness, ActivityStatus.COMPLETED, SortField.DURATION, false));
        assertEquals(List.of("Swim", "Run"), titles(result.rows()));
        assertNull(result.algorithm());
    }

    @Test
    @DisplayName("TC-ACT-09 Query: exact title search uses binary search and returns duplicates")
    @TestSpec(input = "'Morning run', 'Read', 'morning run'; exact title search 'MORNING RUN'",
            expected = "Binary search; 2 rows; master list unchanged")
    void queryBinary() throws IOException {
        controller.createActivity(form("Morning run", fitness, TODAY.minusDays(3), 30, ActivityStatus.COMPLETED));
        controller.createActivity(form("Read", academics, TODAY, 60, ActivityStatus.PLANNED));
        controller.createActivity(form("morning run", fitness, TODAY, 25, ActivityStatus.COMPLETED));
        QueryResult<Activity> result = controller.query(new ActivityQuery("MORNING RUN", SearchMode.EXACT, ExactField.TITLE,
                PartialField.ALL, 0, null, SortField.DATE, true));
        assertEquals("Binary search", result.algorithm());
        assertEquals(2, result.rows().size());
        assertEquals(3, ws.getActivityCount()); // master list untouched
        assertEquals("Morning run", ws.getActivities().get(0).getTitle());
    }

    @Test
    @DisplayName("TC-ACT-10 Query: exact date search with an invalid date gives a validation message")
    @TestSpec(input = "Exact date search '2026-1x-01'",
            expected = "ValidationException mentioning the month")
    void queryBadDate() {
        ValidationException e = assertThrows(ValidationException.class, () -> controller.query(new ActivityQuery(
                "2026-1x-01", SearchMode.EXACT, ExactField.DATE, PartialField.ALL, 0, null, SortField.DATE, true)));
        assertTrue(e.getMessage().contains("month"));
    }

    @Test
    @DisplayName("TC-ACT-11 Query: partial search uses linear search on descriptions")
    @TestSpec(input = "Contains search 'INTRO' in descriptions",
            expected = "Linear search; only 'Essay'")
    void queryLinear() throws IOException {
        controller.createActivity(new ActivityForm("Essay", "Draft the introduction", academics, TODAY.toString(),
                "30", momentum.model.Priority.HIGH, ActivityStatus.PLANNED, 0));
        controller.createActivity(form("Run", fitness, TODAY, 30, ActivityStatus.PLANNED));
        QueryResult<Activity> result = controller.query(new ActivityQuery("INTRO", SearchMode.PARTIAL, ExactField.TITLE,
                PartialField.DESCRIPTION, 0, null, SortField.DATE, true));
        assertEquals("Linear search", result.algorithm());
        assertEquals(List.of("Essay"), titles(result.rows()));
    }

    @Test
    @DisplayName("TC-ACT-12 Saving an unchanged record does not add an undo step")
    @TestSpec(input = "Save a record without changing it",
            expected = "Undo depth stays 1")
    void noOpUpdate() throws IOException {
        Activity a = controller.createActivity(form("Same", academics, TODAY, 10, ActivityStatus.PLANNED));
        controller.updateActivity(a.getId(), form("Same", academics, TODAY, 10, ActivityStatus.PLANNED));
        assertEquals(1, controller.getUndoDepth());
    }

    /**
     * A controller for the same workspace whose saves always fail: a plain file stands where
     * the user's data folder should be, so creating the folder throws an IOException.
     */
    private ActivityController controllerThatCannotSave(Path brokenDataDir) throws IOException {
        Path usersDir = java.nio.file.Files.createDirectories(brokenDataDir.resolve("users"));
        java.nio.file.Files.writeString(usersDir.resolve("alice"), "not a folder");
        return new ActivityController(ws, new FileHandler(brokenDataDir), CLOCK);
    }

    @Test
    @DisplayName("TC-ACT-13 A failed save (IOException) rolls the new activity back")
    @TestSpec(input = "Create 'Revise trees' when the data folder cannot be written",
            expected = "IOException reaches the caller; no activity, empty recent queue, no undo step, no change event")
    void createRollsBackWhenSaveFails(@TempDir Path brokenDataDir) throws IOException {
        ActivityController broken = controllerThatCannotSave(brokenDataDir);
        int[] changeEvents = {0};
        ws.addChangeListener(() -> changeEvents[0]++);

        assertThrows(IOException.class, () -> broken.createActivity(
                form("Revise trees", academics, TODAY, 45, ActivityStatus.COMPLETED)));
        assertEquals(0, ws.getActivityCount());
        assertTrue(broken.getRecentActivities().isEmpty());
        assertEquals(0, broken.getUndoDepth());
        assertEquals(0, changeEvents[0]);
    }

    @Test
    @DisplayName("TC-ACT-14 Failed saves on delete and on undo leave the records as they were")
    @TestSpec(input = "Create A and B (saved); then delete A, and undo, while the data folder cannot be written",
            expected = "Each call throws IOException; A stays at index 0, the queue holds A and B, the undo depth stays 2")
    void deleteAndUndoRollBackWhenSaveFails(@TempDir Path brokenDataDir) throws IOException {
        Activity a = controller.createActivity(form("A", academics, TODAY, 10, ActivityStatus.PLANNED));
        Activity b = controller.createActivity(form("B", academics, TODAY, 20, ActivityStatus.PLANNED));
        ActivityController broken = controllerThatCannotSave(brokenDataDir);

        assertThrows(IOException.class, () -> broken.deleteActivity(a.getId()));
        assertEquals(List.of(a.getId(), b.getId()), ids(ws.getActivities()));
        assertEquals(List.of(b, a), broken.getRecentActivities());
        assertEquals(2, broken.getUndoDepth());

        assertThrows(IOException.class, broken::undo);   // would remove B, but cannot save
        assertEquals(List.of(a.getId(), b.getId()), ids(ws.getActivities()));
        assertEquals(2, broken.getUndoDepth());
    }

    private static List<String> titles(List<Activity> list) {
        List<String> titles = new ArrayList<>();
        for (Activity a : list) {
            titles.add(a.getTitle());
        }
        return titles;
    }
}
