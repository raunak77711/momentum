package momentum.controller;

import static momentum.controller.AdminTestSupport.record;
import static momentum.controller.ControllerTestSupport.CLOCK;
import static momentum.controller.ControllerTestSupport.TODAY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.ZipFile;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.AccountSummary;
import momentum.model.ActivityRecord;
import momentum.model.ActivityStatus;
import momentum.model.AdminStats;
import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.CategoryStat;
import momentum.model.ChartPoint;
import momentum.model.DashboardStats;
import momentum.model.Workspace;

/** Overview statistics, audit log and backup of the Admin Console. */
class AdminOverviewTest {

    @TempDir
    Path dataDir;

    private AdminDashboardController dashboard(AdminTestSupport app, AdminData data) {
        return new AdminDashboardController(data, new UserManagementController(data, app.files), CLOCK);
    }

    private static int sum(List<ChartPoint> points) {
        int sum = 0;
        for (ChartPoint point : points) {
            sum += point.minutes();
        }
        return sum;
    }

    // ================================================================ statistics

    @Test
    @DisplayName("TC-OVR-01 The totals are the sum of what the users see on their own Dashboards")
    @TestSpec(input = "lee and sam (10 sample records each); 'Extra' (45 min, completed today) added for sam",
            expected = "2 users, 1 administrator, 21 records, 15 completed, 2 in progress, 4 planned, 71.4 %; "
                    + "685 minutes; this week and month equal both Dashboards added up")
    void totals() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("lee");
        app.addUser("sam");
        app.setUpAdmin();
        AdminData data = app.openConsole();
        data.activitiesOf("sam").createActivity(
                record(data.getWorkspace("sam"), "Extra", 45, ActivityStatus.COMPLETED));
        AdminStats stats = dashboard(app, data).getStats();

        assertEquals(2, stats.userCount());
        assertEquals(2, stats.activeUserCount());
        assertEquals(1, stats.adminCount());
        assertEquals(21, stats.totalActivities());
        assertEquals(15, stats.completedCount());
        assertEquals(2, stats.inProgressCount());
        assertEquals(4, stats.plannedCount());
        assertEquals(100.0 * 15 / 21, stats.completionRate(), 0.001);
        assertEquals(2 * (40 + 20 + 35 + 45 + 60 + 90 + 30) + 45, stats.completedMinutes());

        DashboardStats lee = new DashboardController(app.stored("lee"), CLOCK).getDashboardStats();
        DashboardStats sam = new DashboardController(app.stored("sam"), CLOCK).getDashboardStats();
        assertEquals(lee.weekMinutes() + sam.weekMinutes(), stats.weekMinutes());
        assertEquals(lee.monthMinutes() + sam.monthMinutes(), stats.monthMinutes());
        for (int i = 0; i < stats.weeklySeries().size(); i++) {
            assertEquals(lee.weeklySeries().get(i).minutes() + sam.weeklySeries().get(i).minutes(),
                    stats.weeklySeries().get(i).minutes());
            assertEquals(lee.weeklySeries().get(i).label(), stats.weeklySeries().get(i).label());
        }
        assertEquals(sum(lee.monthlySeries()) + sum(sam.monthlySeries()), sum(stats.monthlySeries()));
    }

    @Test
    @DisplayName("TC-OVR-02 Category distribution adds up equal names of different accounts (HashMap)")
    @TestSpec(input = "Two accounts with the sample categories; Lee's 'Fitness' renamed to 'FITNESS'; 'Unused' added",
            expected = "One Fitness row with 6 records; counts add up to 20; most records first; empty ones last")
    void categoryDistribution() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("lee");
        app.addUser("sam");
        app.setUpAdmin();
        AdminData data = app.openConsole();
        Workspace lee = data.getWorkspace("lee");
        data.categoriesOf("lee").renameCategory(lee.findCategoryByName("Fitness").getId(), "FITNESS");
        data.categoriesOf("lee").addCategory("Unused");
        List<CategoryStat> stats = dashboard(app, data).getStats().categoryStats();
        int fitnessRows = 0;
        int total = 0;
        for (int i = 0; i < stats.size(); i++) {
            if (stats.get(i).name().equalsIgnoreCase("fitness")) {
                fitnessRows++;
                assertEquals(6, stats.get(i).activityCount());
            }
            total += stats.get(i).activityCount();
            assertTrue(i == 0 || stats.get(i - 1).activityCount() >= stats.get(i).activityCount());
        }
        assertEquals(1, fitnessRows);
        assertEquals(20, total);
    }

    @Test
    @DisplayName("TC-OVR-03 Recent records pass through a Queue of five; recent users are newest first")
    @TestSpec(input = "Six users; the administrator adds R1 to R6 to different accounts at the same clock time",
            expected = "Five newest records; five newest users without the administrator")
    void recentLists() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        for (int i = 1; i <= 6; i++) {
            app.addUser("user" + i);
        }
        app.setUpAdmin();
        AdminData data = app.openConsole();
        for (int i = 1; i <= 6; i++) {
            Workspace workspace = data.getWorkspace("user" + i);
            data.activitiesOf("user" + i).createActivity(record(workspace, "R" + i, 5, ActivityStatus.PLANNED));
        }
        AdminStats stats = dashboard(app, data).getStats();
        assertEquals(5, stats.recentActivities().size());
        for (ActivityRecord record : stats.recentActivities()) {
            // the samples are dated 30 minutes earlier, so only the administrator's records can be here
            assertTrue(record.activity().getTitle().matches("R[2-6]"), record.activity().getTitle());
        }
        assertEquals("R6", stats.recentActivities().get(0).activity().getTitle());
        List<String> names = new ArrayList<>();
        for (AccountSummary account : stats.recentUsers()) {
            names.add(account.username());
        }
        assertEquals(List.of("user6", "user5", "user4", "user3", "user2"), names);
    }

    @Test
    @DisplayName("TC-OVR-04 The figures follow every change and never come from fixed values")
    @TestSpec(input = "No users; then sam; complete a record, deactivate sam, delete sam",
            expected = "All zero with 0 % and labelled charts; 10 records; 8 completed; 0 active; all zero again")
    void refreshAfterChanges() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.setUpAdmin();
        AdminData data = app.openConsole();
        AdminStats empty = dashboard(app, data).getStats();
        assertEquals(0, empty.userCount());
        assertEquals(0, empty.totalActivities());
        assertEquals(0.0, empty.completionRate());
        assertEquals(8, empty.weeklySeries().size());
        assertEquals(6, empty.monthlySeries().size());
        app.auth.logout();
        app.addUser("sam");
        app.auth.loginAdmin("boss", AdminTestSupport.password());

        data = app.openConsole();
        AdminDashboardController dashboard = dashboard(app, data);
        assertEquals(10, dashboard.getStats().totalActivities());
        assertEquals(7, dashboard.getStats().completedCount());
        int planned = data.getWorkspace("sam").getActivities().get(8).getId();
        data.activitiesOf("sam").changeStatus(planned, ActivityStatus.COMPLETED);
        assertEquals(8, dashboard.getStats().completedCount());
        UserManagementController users = new UserManagementController(data, app.files);
        users.setActive("sam", false);
        assertEquals(1, dashboard.getStats().userCount());
        assertEquals(0, dashboard.getStats().activeUserCount());
        users.deleteAccount("sam", "sam");
        assertEquals(0, dashboard.getStats().totalActivities());
    }

    @Test
    @DisplayName("TC-OVR-05 Opening the console never adds demonstration records")
    @TestSpec(input = "sam removes the samples; the administrator opens the console twice",
            expected = "0 records both times; Sam's files identical before and after")
    void noNewSamples() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.register("sam");
        Workspace sam = app.auth.openWorkspace(app.storedUser("sam"));
        new ActivityController(sam, app.files, CLOCK).removeSampleRecords();
        app.auth.logout();
        app.setUpAdmin();
        String before = Files.readString(app.userFile("sam", "activities.csv"));
        assertEquals(0, app.openConsole().getAllRecords().size());
        assertEquals(0, app.openConsole().getAllRecords().size());
        assertEquals(before, Files.readString(app.userFile("sam", "activities.csv")));
    }

    // ================================================================ audit log

    @Test
    @DisplayName("TC-AUD-01 Entries hold time, administrator, action, target and outcome, and survive a restart")
    @TestSpec(input = "Set up 'boss' at 2026-12-22 10:00, add a category for sam, restart, sign in, read the log",
            expected = "Newest first: Signed in, Category created (category:sam/7), Administrator set up")
    void auditPersists() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        app.setUpAdmin();
        app.openConsole().categoriesOf("sam").addCategory("Music");
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        restarted.auth.loginAdmin("boss", AdminTestSupport.password());
        AuditController audit = new AuditController(restarted.auth);
        List<AuditEntry> entries = audit.find("", null, null);
        assertEquals(3, entries.size());
        assertEquals(Action.SIGN_IN, entries.get(0).action());
        assertEquals(new AuditEntry(TODAY.atTime(10, 0), "boss", Action.CATEGORY_CREATED, "category:sam/7",
                Outcome.SUCCESS), entries.get(1));
        assertEquals(Action.ADMIN_SET_UP, entries.get(2).action());
        assertNull(audit.getProblem());
    }

    @Test
    @DisplayName("TC-AUD-02 Search and filter the audit log")
    @TestSpec(input = "Entries for sam and lee; search 'CATEGORY:LEE'; action Category created; outcome Denied; date",
            expected = "1; 2; 1; all of today; none for a text that occurs nowhere")
    void auditSearch() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        app.addUser("lee");
        app.setUpAdmin();
        AdminData data = app.openConsole();
        data.categoriesOf("sam").addCategory("Music");
        data.categoriesOf("lee").addCategory("Music");
        assertThrows(RuntimeException.class,
                () -> new UserManagementController(data, app.files).setActive("boss", false));
        AuditController audit = new AuditController(app.auth);
        assertEquals(1, audit.find("CATEGORY:LEE", null, null).size());
        assertEquals(2, audit.find("", Action.CATEGORY_CREATED, null).size());
        assertEquals(1, audit.find("", null, Outcome.DENIED).size());
        assertEquals(audit.countEntries(), audit.find("2026-12-22", null, null).size());
        assertTrue(audit.find("nothing like this", null, null).isEmpty());
    }

    @Test
    @DisplayName("TC-AUD-03 A log that cannot be saved is reported and saved later")
    @TestSpec(input = "audit-log.csv cannot be written; add a category; make it writable; add another",
            expected = "The change itself succeeds; the page shows the problem; afterwards both entries are in the file")
    void auditSaveProblem() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        app.setUpAdmin();
        AdminData data = app.openConsole();
        Path log = dataDir.resolve("audit-log.csv");
        AdminTestSupport.block(log);
        data.categoriesOf("sam").addCategory("Music");
        AuditController audit = new AuditController(app.auth);
        assertTrue(audit.getProblem().contains("could not be saved"));
        assertEquals(2, audit.countEntries());

        Files.delete(log.resolve("blocked"));
        Files.delete(log);
        data.categoriesOf("sam").addCategory("Chess");
        assertNull(audit.getProblem());
        assertEquals(3, app.storedAudit().size());
    }

    // ================================================================ backup

    @Test
    @DisplayName("TC-BAK-01 A backup holds every data file and leaves the data unchanged")
    @TestSpec(input = "Back up twice with accounts, records and an audit log",
            expected = "Zip with users.csv and Sam's files, identical content; no earlier backup inside; logged")
    void backup() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        app.setUpAdmin();
        AdminData data = app.openConsole();
        BackupController backups = new BackupController(data, app.files);
        backups.createBackup();
        Path file = backups.createBackup();
        assertEquals(dataDir.resolve("backups"), file.getParent());
        assertEquals(Action.BACKUP_CREATED, app.lastAudit().action());
        try (ZipFile zip = new ZipFile(file.toFile())) {
            for (String name : List.of("users.csv", "users/sam/activities.csv", "users/sam/categories.csv")) {
                byte[] copy = zip.getInputStream(zip.getEntry(name)).readAllBytes();
                assertEquals(Files.readString(dataDir.resolve(name)), new String(copy, "UTF-8"));
            }
            assertFalse(zip.stream().anyMatch(entry -> entry.getName().contains("backups")));
        }
    }

    @Test
    @DisplayName("TC-BAK-02 A backup that cannot be written leaves no half-finished file")
    @TestSpec(input = "A file is in the way of the backups folder",
            expected = "IOException; data unchanged; logged as Failed")
    void backupFails() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.setUpAdmin();
        AdminData data = app.openConsole();
        String before = Files.readString(dataDir.resolve("users.csv"));
        Files.writeString(dataDir.resolve("backups"), "not a folder");
        assertThrows(IOException.class, () -> new BackupController(data, app.files).createBackup());
        assertEquals(before, Files.readString(dataDir.resolve("users.csv")));
        assertEquals(Outcome.FAILED, app.lastAudit().outcome());
    }
}
