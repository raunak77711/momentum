package momentum.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.TestData;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.Goal;
import momentum.model.Milestone;
import momentum.model.Priority;
import momentum.model.User;
import momentum.model.Workspace;

class FileHandlerTest {

    @TempDir
    Path dataDir;

    private static Workspace sampleWorkspace(User user) {
        Workspace ws = new Workspace(user);
        ws.addCategory(new Category(1, "Academics"));
        ws.addCategory(new Category(2, "Fitness"));
        Goal goal = new Goal(1, "Pass the module", "Line 1\nLine 2", LocalDate.of(2027, 3, 1),
                LocalDateTime.of(2026, 12, 1, 8, 0), false);
        goal.addMilestone(new Milestone(1, "First", true));
        goal.addMilestone(new Milestone(2, "Second", false));
        goal.addMilestone(new Milestone(3, "Third", false));
        goal.moveMilestone(2, 0); // order is now Third, First, Second
        ws.addGoal(goal);
        for (int id = 1; id <= 7; id++) {
            ws.addActivity(new Activity(id, "Task, \"" + id + "\"", "Notes for " + id + "\nsecond line",
                    id % 2 + 1, LocalDate.of(2026, 12, id), id * 10, Priority.HIGH, ActivityStatus.COMPLETED,
                    id == 3 ? 1 : Activity.NO_GOAL, LocalDateTime.of(2026, 12, 1, 9, id), id == 1));
        }
        return ws;
    }

    @Test
    @DisplayName("TC-FILE-01 Workspace survives a save and reload (persistence after restart)")
    @TestSpec(input = "2 categories, 1 goal with reordered milestones, 7 activities with commas, quotes and line breaks",
            expected = "Identical after reloading: titles, multi-line text, goal link, sample flag, milestone order, recent queue, next ID 8")
    void roundTrip() throws IOException {
        FileHandler handler = new FileHandler(dataDir);
        User user = TestData.user("alice");
        Workspace original = sampleWorkspace(user);
        handler.saveWorkspace(original);

        Workspace loaded = new Workspace(user);
        LoadReport report = new LoadReport();
        new FileHandler(dataDir).loadWorkspace(loaded, report);

        assertFalse(report.hasWarnings(), report.summary());
        assertEquals(7, loaded.getActivityCount());
        Activity third = loaded.findActivity(3);
        assertEquals("Task, \"3\"", third.getTitle());
        assertEquals("Notes for 3\nsecond line", third.getDescription());
        assertEquals(1, third.getGoalId());
        assertTrue(loaded.findActivity(1).isSample());
        assertEquals(List.of("Third", "First", "Second"), milestoneTitles(loaded.findGoal(1)));
        assertEquals("Line 1\nLine 2", loaded.findGoal(1).getDescription());
        assertTrue(loaded.isCategoryNameTaken("academics"));
        assertEquals(List.of(3, 4, 5, 6, 7), ids(loaded.getRecentActivities().oldestFirst()));
        assertEquals(8, loaded.takeNextActivityId());
    }

    @Test
    @DisplayName("TC-FILE-02 Missing files load as an empty workspace without errors")
    @TestSpec(input = "Empty data folder",
            expected = "Empty workspace, no warnings, no users")
    void missingFiles() throws IOException {
        Workspace ws = new Workspace(TestData.user("nobody"));
        LoadReport report = new LoadReport();
        new FileHandler(dataDir).loadWorkspace(ws, report);
        assertEquals(0, ws.getActivityCount());
        assertFalse(report.hasWarnings());
        assertTrue(new FileHandler(dataDir).loadUsers(new LoadReport()).isEmpty());
    }

    @Test
    @DisplayName("TC-FILE-03 Empty files load as no records")
    @TestSpec(input = "Empty activities.csv and categories.csv",
            expected = "No records and no warnings")
    void emptyFiles() throws IOException {
        Path dir = dataDir.resolve("users").resolve("bob");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("activities.csv"), "");
        Files.writeString(dir.resolve("categories.csv"), "");
        Workspace ws = new Workspace(TestData.user("bob"));
        LoadReport report = new LoadReport();
        new FileHandler(dataDir).loadWorkspace(ws, report);
        assertEquals(0, ws.getActivityCount());
        assertFalse(report.hasWarnings());
    }

    @Test
    @DisplayName("TC-FILE-04 Malformed rows are skipped, reported, and the original file is backed up")
    @TestSpec(input = "Saved file plus 3 bad rows (month 13, duration 'ten', too few columns)",
            expected = "The 7 good rows load; warning names activities.csv; damaged copy backed up")
    void malformedRows() throws IOException {
        FileHandler handler = new FileHandler(dataDir);
        handler.saveWorkspace(sampleWorkspace(TestData.user("carol")));
        Path file = dataDir.resolve("users").resolve("carol").resolve("activities.csv");
        String content = Files.readString(file, StandardCharsets.UTF_8)
                + "99,Broken date,,1,2026-13-45,10,HIGH,COMPLETED,0,2026-12-01T09:00,false\n"
                + "98,Bad number,,1,2026-12-01,ten,HIGH,COMPLETED,0,2026-12-01T09:00,false\n"
                + "97,Too few columns\n";
        Files.writeString(file, content, StandardCharsets.UTF_8);

        Workspace ws = new Workspace(TestData.user("carol"));
        LoadReport report = new LoadReport();
        new FileHandler(dataDir).loadWorkspace(ws, report);

        assertEquals(7, ws.getActivityCount());
        assertTrue(report.hasWarnings());
        assertTrue(report.summary().contains("activities.csv"));
        try (Stream<Path> files = Files.list(file.getParent())) {
            assertTrue(files.anyMatch(p -> p.getFileName().toString().startsWith("activities.csv.damaged-")));
        }
    }

    @Test
    @DisplayName("TC-FILE-05 A file with an unclosed quote is reported instead of crashing")
    @TestSpec(input = "categories.csv containing an unclosed quote",
            expected = "Warning 'could not be read' instead of a crash")
    void unreadableFile() throws IOException {
        Path dir = dataDir.resolve("users").resolve("dave");
        Files.createDirectories(dir);
        Files.writeString(dir.resolve("categories.csv"), "id,name\n1,\"Fitness\n");
        Workspace ws = new Workspace(TestData.user("dave"));
        LoadReport report = new LoadReport();
        new FileHandler(dataDir).loadWorkspace(ws, report);
        assertTrue(report.summary().contains("could not be read"));
    }

    @Test
    @DisplayName("TC-FILE-06 Safe replacement leaves no temporary files behind")
    @TestSpec(input = "Write 'first', then 'second' to x.csv",
            expected = "File contains 'second'; no temporary file left")
    void atomicWrite() throws IOException {
        Path target = dataDir.resolve("x.csv");
        FileHandler.writeAtomically(target, "first");
        FileHandler.writeAtomically(target, "second");
        assertEquals("second", Files.readString(target));
        try (Stream<Path> files = Files.list(dataDir)) {
            assertEquals(1, files.count());
        }
    }

    @Test
    @DisplayName("TC-FILE-07 Users file stores salt and hash, never the password")
    @TestSpec(input = "Account saved with password 'password1'",
            expected = "users.csv does not contain 'password1'; the name reloads")
    void usersFile() throws IOException {
        FileHandler handler = new FileHandler(dataDir);
        String salt = PasswordUtil.generateSalt();
        handler.saveUsers(List.of(new User("erin", "Erin Example", salt,
                PasswordUtil.hash("password1".toCharArray(), salt, 1000), 1000, LocalDateTime.of(2026, 12, 1, 9, 0))));
        String text = Files.readString(dataDir.resolve("users.csv"), StandardCharsets.UTF_8);
        assertFalse(text.contains("password1"));
        assertEquals("Erin Example", handler.loadUsers(new LoadReport()).get(0).getDisplayName());
    }

    private static List<String> milestoneTitles(Goal goal) {
        List<String> titles = new ArrayList<>();
        for (Milestone m : goal.getMilestones()) {
            titles.add(m.getTitle());
        }
        return titles;
    }

    private static List<Integer> ids(List<Activity> list) {
        List<Integer> ids = new ArrayList<>();
        for (Activity a : list) {
            ids.add(a.getId());
        }
        return ids;
    }
}
