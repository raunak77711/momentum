package momentum.controller;

import static momentum.controller.AdminTestSupport.record;
import static momentum.controller.ControllerTestSupport.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.controller.ActivityQuery.SearchMode;
import momentum.controller.RecordQuery.DateFilter;
import momentum.model.Activity;
import momentum.model.ActivityRecord;
import momentum.model.ActivityStatus;
import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Workspace;
import momentum.util.SearchUtil.ExactField;
import momentum.util.SearchUtil.PartialField;
import momentum.util.SortUtil.SortField;
import momentum.util.ValidationException;

/** Records and categories of all accounts. 'lee' and 'sam' start with the ten sample records each. */
class AdminRecordsTest {

    @TempDir
    Path dataDir;
    private AdminTestSupport app;
    private AdminData data;
    private RecordManagementController records;

    @BeforeEach
    void signInAsAdministrator() throws IOException {
        app = new AdminTestSupport(dataDir);
        app.addUser("lee");
        app.addUser("sam");
        app.setUpAdmin();
        data = app.openConsole();
        records = new RecordManagementController(data, ControllerTestSupport.CLOCK);
    }

    private ActivityQuery search(SearchMode mode, ExactField exact, PartialField partial, String text,
                                 ActivityStatus status, SortField sort, boolean ascending) {
        return new ActivityQuery(text, mode, exact, partial, 0, status, sort, ascending);
    }

    private List<ActivityRecord> find(String owner, String category, DateFilter dates, ActivityQuery details) {
        return records.query(new RecordQuery(owner, category, dates, details)).rows();
    }

    // ================================================================ CRUD

    @Test
    @DisplayName("TC-REC-01 Create, edit and delete a record of a chosen account")
    @TestSpec(input = "For 'sam': create 'Added by admin', change its duration to 55, delete it",
            expected = "Each step saved in Sam's files only; Lee's file identical; three audit entries activity:sam/11")
    void crudForOneAccount() throws IOException {
        String lee = Files.readString(app.userFile("lee", "activities.csv"));
        Workspace sam = data.getWorkspace("sam");
        ActivityController controller = data.activitiesOf("sam");

        int id = controller.createActivity(record(sam, "Added by admin", 30, ActivityStatus.PLANNED)).getId();
        assertEquals("Added by admin", app.stored("sam").findActivity(id).getTitle());
        controller.updateActivity(id, record(sam, "Added by admin", 55, ActivityStatus.COMPLETED));
        assertEquals(55, app.stored("sam").findActivity(id).getDurationMinutes());
        controller.deleteActivity(id);
        assertNull(app.stored("sam").findActivity(id));

        assertEquals(lee, Files.readString(app.userFile("lee", "activities.csv")));
        List<AuditEntry> log = app.storedAudit();
        Action[] expected = {Action.RECORD_CREATED, Action.RECORD_UPDATED, Action.RECORD_DELETED};
        for (int i = 0; i < 3; i++) {
            AuditEntry entry = log.get(log.size() - 3 + i);
            assertEquals(expected[i], entry.action());
            assertEquals("activity:sam/" + id, entry.target());
            assertEquals("boss", entry.administrator());
        }
    }

    @Test
    @DisplayName("TC-REC-02 The administrator follows the same validation rules as the user")
    @TestSpec(input = "Blank title; duration -5; a category number that only another account has",
            expected = "ValidationException each time; nothing saved and nothing logged")
    void sameValidation() throws IOException {
        int leesCategory = data.categoriesOf("lee").addCategory("Only Lee").getId();
        int logged = app.storedAudit().size();
        ActivityController controller = data.activitiesOf("sam");
        int category = data.getWorkspace("sam").getCategories().get(0).getId();
        assertThrows(ValidationException.class, () -> controller.createActivity(
                ControllerTestSupport.form(" ", category, TODAY, 10, ActivityStatus.PLANNED)));
        assertThrows(ValidationException.class, () -> controller.createActivity(
                ControllerTestSupport.form("Title", category, TODAY, -5, ActivityStatus.PLANNED)));
        assertThrows(ValidationException.class, () -> controller.createActivity(
                ControllerTestSupport.form("Title", leesCategory, TODAY, 10, ActivityStatus.PLANNED)));
        assertEquals(10, app.stored("sam").getActivityCount());
        assertEquals(logged, app.storedAudit().size());
    }

    @Test
    @DisplayName("TC-REC-03 Undo reverses the latest change, whichever account it was in (Stack)")
    @TestSpec(input = "Delete Sam's first record, then Lee's first; undo twice",
            expected = "Lee's record returns first, then Sam's, each at index 0; then nothing is left to undo; logged")
    void undoAcrossAccounts() throws IOException {
        Activity sams = data.getWorkspace("sam").getActivities().get(0);
        Activity lees = data.getWorkspace("lee").getActivities().get(0);
        data.activitiesOf("sam").deleteActivity(sams.getId());
        data.activitiesOf("lee").deleteActivity(lees.getId());

        assertEquals("lee", data.ownerOfLastChange());
        data.activitiesOf(data.ownerOfLastChange()).undo();
        assertEquals(lees.getId(), app.stored("lee").getActivities().get(0).getId());
        assertEquals("sam", data.ownerOfLastChange());
        data.activitiesOf(data.ownerOfLastChange()).undo();
        assertEquals(sams.getId(), app.stored("sam").getActivities().get(0).getId());
        assertNull(data.ownerOfLastChange());
        assertEquals(Action.CHANGE_UNDONE, app.lastAudit().action());
    }

    @Test
    @DisplayName("TC-REC-04 A failed save is rolled back and logged as Failed")
    @TestSpec(input = "Sam's activities.csv cannot be written; create and delete a record",
            expected = "IOException; still 10 records in memory; nothing to undo; entries with outcome Failed")
    void failedSaveIsRolledBack() throws IOException {
        Workspace sam = data.getWorkspace("sam");
        AdminTestSupport.block(app.userFile("sam", "activities.csv"));
        ActivityController controller = data.activitiesOf("sam");
        assertThrows(IOException.class, () -> controller.createActivity(record(sam, "Lost", 5, ActivityStatus.PLANNED)));
        assertEquals(Outcome.FAILED, app.lastAudit().outcome());
        assertThrows(IOException.class, () -> controller.deleteActivity(sam.getActivities().get(0).getId()));
        assertEquals(10, sam.getActivityCount());
        assertNull(data.ownerOfLastChange());
    }

    @Test
    @DisplayName("TC-REC-05 The user finds the administrator's changes at the next sign-in")
    @TestSpec(input = "Administrator adds 'From admin' for 'sam'; log out; Sam signs in after a restart",
            expected = "Sam has 11 records including the new one, first in the recent Queue; samples not added again")
    void userSeesTheChange() throws IOException {
        data.activitiesOf("sam").createActivity(
                record(data.getWorkspace("sam"), "From admin", 15, ActivityStatus.PLANNED));
        app.auth.logout();
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        Workspace sam = restarted.auth.openWorkspace(restarted.auth.login("sam", AdminTestSupport.password()));
        assertEquals(11, sam.getActivityCount());
        assertEquals("From admin", sam.getRecentActivities().newestFirst().get(0).getTitle());
    }

    // ================================================================ filter, search, sort

    @Test
    @DisplayName("TC-REC-06 Filter records by user, category, status and date")
    @TestSpec(input = "20 sample records: @sam; Fitness; Completed; Today; After today; all four together",
            expected = "10; 6; 14; 6; 2; exactly Sam's completed Fitness record of today")
    void filters() {
        ActivityQuery any = ActivityQuery.showAll();
        ActivityQuery completed = search(SearchMode.PARTIAL, ExactField.TITLE, PartialField.ALL, "",
                ActivityStatus.COMPLETED, SortField.DATE, false);
        assertEquals(20, find(null, null, DateFilter.ANY, any).size());
        assertEquals(10, find("sam", null, DateFilter.ANY, any).size());
        assertEquals(6, find(null, " fitness ", DateFilter.ANY, any).size());
        assertEquals(14, find(null, null, DateFilter.ANY, completed).size());
        assertEquals(6, find(null, null, DateFilter.TODAY, any).size());
        assertEquals(2, find(null, null, DateFilter.UPCOMING, any).size());
        List<ActivityRecord> one = find("sam", "Fitness", DateFilter.TODAY, completed);
        assertEquals(1, one.size());
        assertEquals("sam", one.get(0).owner());
        assertEquals("Morning run", one.get(0).activity().getTitle());
    }

    @Test
    @DisplayName("TC-REC-07 The date periods have exact limits")
    @TestSpec(input = "Today = Tue 2026-12-22; dates at both edges of each period",
            expected = "Week 21-27 Dec, month 1-31 Dec, last 30 days 23 Nov - 22 Dec")
    void datePeriods() {
        assertTrue(DateFilter.THIS_WEEK.includes(TODAY.minusDays(1), TODAY));
        assertFalse(DateFilter.THIS_WEEK.includes(TODAY.minusDays(2), TODAY));
        assertTrue(DateFilter.THIS_WEEK.includes(TODAY.plusDays(5), TODAY));
        assertFalse(DateFilter.THIS_WEEK.includes(TODAY.plusDays(6), TODAY));
        assertTrue(DateFilter.THIS_MONTH.includes(TODAY.withDayOfMonth(1), TODAY));
        assertFalse(DateFilter.THIS_MONTH.includes(TODAY.withDayOfMonth(1).minusDays(1), TODAY));
        assertTrue(DateFilter.LAST_30_DAYS.includes(TODAY.minusDays(29), TODAY));
        assertFalse(DateFilter.LAST_30_DAYS.includes(TODAY.minusDays(30), TODAY));
        assertFalse(DateFilter.LAST_30_DAYS.includes(TODAY.plusDays(1), TODAY));
        assertFalse(DateFilter.UPCOMING.includes(TODAY, TODAY));
    }

    @Test
    @DisplayName("TC-REC-08 Exact search uses binary search over the records of all accounts")
    @TestSpec(input = "Exact title 'MORNING RUN'; exact date 2026-12-22; exact date '2026-12'",
            expected = "All 4 (two per account); all 6 of that day; ValidationException for the incomplete date")
    void binarySearch() {
        ActivityQuery title = search(SearchMode.EXACT, ExactField.TITLE, PartialField.ALL, "MORNING RUN", null,
                SortField.DATE, false);
        QueryResult<ActivityRecord> result = records.query(new RecordQuery(null, null, DateFilter.ANY, title));
        assertEquals("Binary search", result.algorithm());
        assertEquals(4, result.rows().size());
        assertEquals(6, find(null, null, DateFilter.ANY, search(SearchMode.EXACT, ExactField.DATE, PartialField.ALL,
                TODAY.toString(), null, SortField.DATE, false)).size());
        assertThrows(ValidationException.class, () -> find(null, null, DateFilter.ANY, search(SearchMode.EXACT,
                ExactField.DATE, PartialField.ALL, "2026-12", null, SortField.DATE, false)));
    }

    @Test
    @DisplayName("TC-REC-09 Contains search uses linear search over title, description and date")
    @TestSpec(input = "'spaced repetition' in any field; the same in title only; '2026-12-22' in date",
            expected = "2 records (from the description); none; 6 records")
    void linearSearch() {
        QueryResult<ActivityRecord> result = records.query(new RecordQuery(null, null, DateFilter.ANY,
                search(SearchMode.PARTIAL, ExactField.TITLE, PartialField.ALL, "spaced repetition", null,
                        SortField.DATE, false)));
        assertEquals("Linear search", result.algorithm());
        assertEquals(2, result.rows().size());
        assertTrue(find(null, null, DateFilter.ANY, search(SearchMode.PARTIAL, ExactField.TITLE, PartialField.TITLE,
                "spaced repetition", null, SortField.DATE, false)).isEmpty());
        assertEquals(6, find(null, null, DateFilter.ANY, search(SearchMode.PARTIAL, ExactField.TITLE,
                PartialField.DATE, "2026-12-22", null, SortField.DATE, false)).size());
    }

    @Test
    @DisplayName("TC-REC-10 Merge sort orders the records of all accounts by date, duration and priority")
    @TestSpec(input = "Sort 20 records by each field in both directions",
            expected = "Neighbouring rows always in order; all 20 records present")
    void sorting() {
        for (SortField field : SortField.values()) {
            for (boolean ascending : new boolean[] {true, false}) {
                List<ActivityRecord> rows = find(null, null, DateFilter.ANY, search(SearchMode.PARTIAL,
                        ExactField.TITLE, PartialField.ALL, "", null, field, ascending));
                assertEquals(20, rows.size());
                for (int i = 1; i < rows.size(); i++) {
                    int order = field.getComparator().compare(rows.get(i - 1).activity(), rows.get(i).activity());
                    assertTrue(ascending ? order <= 0 : order >= 0, field + " ascending " + ascending);
                }
            }
        }
    }

    // ================================================================ categories

    @Test
    @DisplayName("TC-REC-11 Categories are managed per account with the user's duplicate rule")
    @TestSpec(input = "Add 'Music' for sam and for lee; add ' music ' for sam again; rename Sam's to 'Guitar'",
            expected = "Both accounts get their own; the duplicate is refused; Lee's category keeps its name; logged")
    void categoriesPerAccount() throws IOException {
        CategoryController sam = data.categoriesOf("sam");
        int samsId = sam.addCategory("Music").getId();
        data.categoriesOf("lee").addCategory("Music");
        assertThrows(ValidationException.class, () -> sam.addCategory(" music "));
        sam.renameCategory(samsId, "Guitar");
        assertNotNull(app.stored("sam").findCategoryByName("Guitar"));
        assertNull(app.stored("sam").findCategoryByName("Music"));
        assertNotNull(app.stored("lee").findCategoryByName("Music"));
        assertEquals("category:sam/" + samsId, app.lastAudit().target());
        List<String> names = records.getCategoryNames(null);
        assertEquals(List.of("Academics", "Creative Work", "Fitness", "Guitar", "Music", "Personal Development",
                "Programming", "Research"), names);
    }

    @Test
    @DisplayName("TC-REC-12 A category in use is only deleted after its records have been moved")
    @TestSpec(input = "Delete Sam's 'Fitness' (3 records); then move them to 'Academics' and delete",
            expected = "Refused first; then 3 records moved, category gone; Lee's 'Fitness' untouched")
    void deleteCategoryInUse() throws IOException {
        CategoryController sam = data.categoriesOf("sam");
        Workspace workspace = data.getWorkspace("sam");
        int fitness = workspace.findCategoryByName("Fitness").getId();
        int academics = workspace.findCategoryByName("Academics").getId();
        assertThrows(ValidationException.class, () -> sam.deleteCategory(fitness));
        assertEquals(3, sam.moveActivitiesAndDelete(fitness, academics));
        assertNull(app.stored("sam").findCategoryByName("Fitness"));
        assertEquals(10, app.stored("sam").getActivityCount());
        assertNotNull(app.stored("lee").findCategoryByName("Fitness"));
        assertEquals(Action.CATEGORY_DELETED, app.lastAudit().action());
    }

    // ================================================================ change events

    @Test
    @DisplayName("TC-REC-13 Every change tells the console to refresh")
    @TestSpec(input = "Listener on the console data; create a record, add a category, deactivate and delete an account",
            expected = "One event per change")
    void changeEvents() throws IOException {
        List<String> events = new ArrayList<>();
        data.addChangeListener(() -> events.add("changed"));
        data.activitiesOf("sam").createActivity(record(data.getWorkspace("sam"), "New", 5, ActivityStatus.PLANNED));
        assertEquals(1, events.size());
        data.categoriesOf("sam").addCategory("Music");
        assertEquals(2, events.size());
        UserManagementController users = new UserManagementController(data, app.files);
        users.setActive("lee", false);
        assertEquals(3, events.size());
        users.deleteAccount("lee", "lee");
        assertEquals(4, events.size());
    }
}
