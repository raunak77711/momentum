package momentum.controller;

import static momentum.controller.AdminTestSupport.password;
import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.ActivityStatus;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Role;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.LoadReport;
import momentum.util.ValidationException;

/** Who may do what, checked below the screens: in the controllers and in FileHandler. */
class AccessControlTest {

    @TempDir
    Path dataDir;

    @Test
    @DisplayName("TC-SEC-01 A user cannot load or save another account's records")
    @TestSpec(input = "Signed in as 'sam': load, save activities, categories and goals of 'lee'",
            expected = "AuthorizationException each time; Lee's files unchanged")
    void accountIsolation() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        User lee = app.addUser("lee");
        app.register("sam");
        String before = Files.readString(app.userFile("lee", "activities.csv"));
        Workspace target = new Workspace(lee);
        assertThrows(AuthorizationException.class, () -> app.files.loadWorkspace(target, new LoadReport()));
        assertThrows(AuthorizationException.class, () -> app.files.saveActivities(target));
        assertThrows(AuthorizationException.class, () -> app.files.saveCategories(target));
        assertThrows(AuthorizationException.class, () -> app.files.saveGoals(target));
        assertThrows(AuthorizationException.class, () -> app.auth.openWorkspace(lee));
        assertEquals(before, Files.readString(app.userFile("lee", "activities.csv")));
    }

    @Test
    @DisplayName("TC-SEC-02 An ordinary user cannot use any administrator controller")
    @TestSpec(input = "Signed in as 'sam': load the console data, list, deactivate and delete accounts, read the log, "
            + "back up",
            expected = "AuthorizationException each time; nothing changed; the attempts are logged as Denied")
    void userCannotAdminister() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("lee");
        app.register("sam");
        AdminData data = new AdminData(app.auth, app.files, ControllerTestSupport.CLOCK);
        UserManagementController users = new UserManagementController(data, app.files);
        assertThrows(AuthorizationException.class, data::loadAll);
        assertThrows(AuthorizationException.class, data::getAllRecords);
        assertThrows(AuthorizationException.class, users::getAccounts);
        assertThrows(AuthorizationException.class, () -> users.setActive("lee", false));
        assertThrows(AuthorizationException.class, () -> users.deleteAccount("lee", "lee"));
        assertThrows(AuthorizationException.class, () -> new AuditController(app.auth).find("", null, null));
        assertThrows(AuthorizationException.class, () -> new BackupController(data, app.files).createBackup());
        assertThrows(AuthorizationException.class, () -> app.files.setAsideUserData("lee"));
        assertThrows(AuthorizationException.class, () -> app.files.createBackup());

        assertTrue(app.storedUser("lee").isActive());
        assertTrue(Files.exists(app.userFile("lee", "activities.csv")));
        assertFalse(Files.exists(dataDir.resolve("backups")));
        assertEquals(Action.ACCESS_REFUSED, app.lastAudit().action());
        assertEquals(Outcome.DENIED, app.lastAudit().outcome());
        assertEquals("account:sam", app.lastAudit().target());
    }

    @Test
    @DisplayName("TC-SEC-03 Nothing is available before signing in")
    @TestSpec(input = "Nobody signed in: open Sam's records, administrator check",
            expected = "AuthorizationException")
    void signedOut() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        User sam = app.addUser("sam");
        assertThrows(AuthorizationException.class, () -> app.auth.openWorkspace(sam));
        assertThrows(AuthorizationException.class, () -> app.auth.getAuthorization().requireAdmin());
    }

    @Test
    @DisplayName("TC-SEC-04 The role cannot be raised through the account list")
    @TestSpec(input = "Add an ADMIN account through addUser; a second administrator; a User object copied with ADMIN",
            expected = "AuthorizationException each time; the stored role decides, not the object in memory")
    void noRoleEscalation() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        User sam = app.register("sam");
        User forged = new User(sam.getId(), "sam", "Sam", sam.getSalt(), sam.getPasswordHash(), sam.getIterations(),
                sam.getCreatedAt(), Role.ADMIN, true);
        User other = new User(0, "eve", "Eve", "c2FsdA==", "aGFzaA==", 1, sam.getCreatedAt(), Role.ADMIN, true);
        assertThrows(AuthorizationException.class, () -> app.auth.getAccounts().addUser(other));
        assertTrue(forged.isAdmin());
        assertThrows(AuthorizationException.class, () -> app.auth.getAuthorization().requireAdmin());
        app.auth.logout();
        app.setUpAdmin();
        assertThrows(AuthorizationException.class, () -> app.auth.getAccounts().addAdministrator(other));
        assertEquals(Role.USER, app.storedUser("sam").getRole());
    }

    @Test
    @DisplayName("TC-SEC-05 A username ending with a dot cannot open another account's folder")
    @TestSpec(input = "Account 'sam' exists; register 'sam.' (Windows ignores a dot at the end of a folder name)",
            expected = "Refused on the username field; such a row typed into users.csv is skipped")
    void trailingDot() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        assertThrows(ValidationException.class,
                () -> app.auth.register("Someone Else", "sam.", password(), password()));

        Path users = dataDir.resolve("users.csv");
        String row = Files.readAllLines(users).get(1);
        Files.writeString(users, Files.readString(users) + row.replaceFirst("1,sam,", "2,sam.,") + "\n");
        LoadReport report = new AdminTestSupport(dataDir).auth.checkUsersFile();
        assertTrue(report.summary().contains("repeated username"));
    }

    @Test
    @DisplayName("TC-SEC-06 A username in users.csv that leads to another folder is refused")
    @TestSpec(input = "users.csv edited by hand: username '../elsewhere'",
            expected = "The row is skipped and reported")
    void pathInUsername() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        Path users = dataDir.resolve("users.csv");
        Files.writeString(users, Files.readString(users).replace(",sam,", ",../elsewhere,"));
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        assertTrue(restarted.auth.checkUsersFile().hasWarnings());
        assertThrows(IllegalArgumentException.class, () -> restarted.files.getUserDir("../elsewhere"));
    }

    @Test
    @DisplayName("TC-SEC-07 The user's own work still passes every check")
    @TestSpec(input = "Signed in as 'sam': create, edit and delete a record, add a category",
            expected = "No exception; changes saved")
    void ownRecordsStillWork() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        User sam = app.register("sam");
        Workspace workspace = app.auth.openWorkspace(sam);
        ActivityController activities = new ActivityController(workspace, app.files, ControllerTestSupport.CLOCK);
        int before = workspace.getActivityCount();
        int id = activities.createActivity(AdminTestSupport.record(workspace, "My record", 20, ActivityStatus.PLANNED))
                .getId();
        activities.changeStatus(id, ActivityStatus.COMPLETED);
        assertEquals(before + 1, app.stored("sam").getActivityCount());
        activities.deleteActivity(id);
        assertDoesNotThrow(() -> new CategoryController(workspace, app.files).addCategory("Music"));
        assertEquals(before, app.stored("sam").getActivityCount());
        assertTrue(app.storedAudit().isEmpty()); // a user's own changes are not in the administrators' log
    }
}
