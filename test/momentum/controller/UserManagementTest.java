package momentum.controller;

import static momentum.controller.AdminTestSupport.password;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.lang.reflect.RecordComponent;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.controller.UserManagementController.AccountSort;
import momentum.model.AccountSummary;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.ValidationException;

/** User management of the Admin Console. Accounts: lee, sam, ann (in this order) and the administrator boss. */
class UserManagementTest {

    @TempDir
    Path dataDir;
    private AdminTestSupport app;
    private AdminData data;
    private UserManagementController users;

    @BeforeEach
    void signInAsAdministrator() throws IOException {
        app = new AdminTestSupport(dataDir);
        app.addUser("lee");
        app.addUser("sam");
        app.addUser("ann");
        app.setUpAdmin();
        data = app.openConsole();
        users = new UserManagementController(data, app.files);
    }

    @Test
    @DisplayName("TC-USR-01 The account list shows every account with its stored details")
    @TestSpec(input = "Accounts lee, sam, ann and the administrator boss",
            expected = "Four rows numbered 1 to 4; role, state and activity count as stored; no field for a hash or salt")
    void listAccounts() {
        List<AccountSummary> accounts = users.getAccounts();
        assertEquals(List.of("lee", "sam", "ann", "boss"), names(accounts));
        for (int i = 0; i < 4; i++) {
            assertEquals(i + 1, accounts.get(i).id());
        }
        assertEquals(10, accounts.get(0).activityCount()); // the sample records of a new account
        assertEquals(7, accounts.get(0).completedCount());
        assertTrue(accounts.get(3).isAdmin());
        assertEquals(0, accounts.get(3).activityCount());
        for (RecordComponent field : AccountSummary.class.getRecordComponents()) {
            assertFalse(field.getName().toLowerCase().matches(".*(hash|salt|password|iteration).*"), field.getName());
        }
    }

    @Test
    @DisplayName("TC-USR-02 Search and sort accounts")
    @TestSpec(input = "Search 'AN'; search '2'; sort by username both ways, by role and by activity count",
            expected = "ann; account number 2 (sam); a-z and z-a; the administrator last; equal counts keep their order")
    void searchAndSort() throws IOException {
        assertEquals(List.of("ann"), names(users.findAccounts(" AN ", AccountSort.CREATED, true)));
        assertEquals(List.of("sam"), names(users.findAccounts("2", AccountSort.CREATED, true)));
        assertEquals(List.of("ann", "boss", "lee", "sam"), names(users.findAccounts("", AccountSort.USERNAME, true)));
        assertEquals(List.of("sam", "lee", "boss", "ann"), names(users.findAccounts("", AccountSort.USERNAME, false)));
        assertEquals("boss", names(users.findAccounts("", AccountSort.ROLE, true)).get(3));
        Workspace sam = data.getWorkspace("sam");
        data.activitiesOf("sam").deleteActivity(sam.getActivities().get(0).getId());
        assertEquals(List.of("lee", "ann", "sam", "boss"), names(users.findAccounts("", AccountSort.ACTIVITIES, false)));
        assertTrue(users.findAccounts("nobody", AccountSort.CREATED, true).isEmpty());
    }

    @Test
    @DisplayName("TC-USR-03 A deactivated account cannot sign in; its records are kept; activating restores it")
    @TestSpec(input = "Deactivate 'sam'; sign in; activate 'sam'; sign in",
            expected = "\"This account has been deactivated...\", then signed in; all 10 records still there; both logged")
    void deactivateAndActivate() throws IOException {
        users.setActive("sam", false);
        assertFalse(app.storedUser("sam").isActive());
        assertEquals(Action.ACCOUNT_DEACTIVATED, app.lastAudit().action());

        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        ValidationException e = assertThrows(ValidationException.class, () -> restarted.auth.login("sam", password()));
        assertTrue(e.getMessage().startsWith("This account has been deactivated."));
        assertEquals("Incorrect username or password.", assertThrows(ValidationException.class,
                () -> restarted.auth.login("sam", "password2".toCharArray())).getMessage());

        users.setActive("sam", true);
        assertEquals("account:sam", app.lastAudit().target());
        AdminTestSupport again = new AdminTestSupport(dataDir);
        assertEquals(10, again.auth.openWorkspace(again.auth.login("sam", password())).getActivityCount());
    }

    @Test
    @DisplayName("TC-USR-04 Deleting an account needs its username typed and removes only that account")
    @TestSpec(input = "Delete 'sam' confirmed with 'lee', then with 'Sam'",
            expected = "Refused with nothing changed; then account and folder gone; lee and ann unchanged; logged")
    void deleteAccount() throws IOException {
        String lee = Files.readString(app.userFile("lee", "activities.csv"));
        assertThrows(ValidationException.class, () -> users.deleteAccount("sam", "lee"));
        assertNotNull(app.storedUser("sam"));

        users.deleteAccount("sam", " Sam ");
        assertNull(app.storedUser("sam"));
        assertFalse(Files.exists(dataDir.resolve("users/sam")));
        assertFalse(Files.exists(dataDir.resolve("users/~deleted-sam")));
        assertEquals(lee, Files.readString(app.userFile("lee", "activities.csv")));
        assertEquals(List.of("lee", "ann", "boss"), names(users.getAccounts()));
        assertEquals(List.of("lee", "ann"), data.getOwners());
        assertEquals(Action.ACCOUNT_DELETED, app.lastAudit().action());
    }

    @Test
    @DisplayName("TC-USR-05 The number of a deleted account is not given to a new one")
    @TestSpec(input = "Delete 'ann' (number 3) after 'boss' got number 4; restart; register 'ann' again",
            expected = "The new account has number 5 and starts with its own records")
    void numbersAreNotReused() throws IOException {
        users.deleteAccount("ann", "ann");
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        assertEquals(5, restarted.addUser("ann").getId());
    }

    @Test
    @DisplayName("TC-USR-06 The last administrator can be neither deactivated nor deleted")
    @TestSpec(input = "Deactivate and delete 'boss' through the page's controller and through the account list",
            expected = "AuthorizationException each time; still an active administrator; attempts logged as Denied")
    void lastAdministrator() throws IOException {
        assertThrows(AuthorizationException.class, () -> users.setActive("boss", false));
        assertEquals(Outcome.DENIED, app.lastAudit().outcome());
        assertThrows(AuthorizationException.class, () -> users.deleteAccount("boss", "boss"));
        assertEquals(Outcome.DENIED, app.lastAudit().outcome());
        assertThrows(AuthorizationException.class, () -> app.auth.getAccounts().setActive("boss", false));
        assertThrows(AuthorizationException.class, () -> app.auth.getAccounts().remove("boss"));
        assertTrue(app.storedUser("boss").isActive());
    }

    @Test
    @DisplayName("TC-USR-07 If the accounts file cannot be saved, nothing changes")
    @TestSpec(input = "users.csv cannot be written; deactivate and delete 'sam'",
            expected = "IOException; 'sam' still active with all files in place; attempts logged as Failed")
    void failedSave() throws IOException {
        AdminTestSupport.block(dataDir.resolve("users.csv"));
        assertThrows(IOException.class, () -> users.setActive("sam", false));
        assertThrows(IOException.class, () -> users.deleteAccount("sam", "sam"));
        assertTrue(users.getAccount("sam").active());
        assertTrue(Files.exists(app.userFile("sam", "activities.csv")));
        assertEquals(10, data.getWorkspace("sam").getActivityCount());
        assertEquals(Action.ACCOUNT_DELETED, app.lastAudit().action());
        assertEquals(Outcome.FAILED, app.lastAudit().outcome());
    }

    @Test
    @DisplayName("TC-USR-08 An account whose files cannot be read is reported, not shown as empty")
    @TestSpec(input = "Sam's activities.csv cannot be read; reload the console",
            expected = "A warning names @sam; count unavailable; no controller to save with; the others still work")
    void unreadableAccount() throws IOException {
        AdminTestSupport.block(app.userFile("sam", "activities.csv"));
        assertTrue(data.loadAll().summary().contains("@sam"));
        assertFalse(users.getAccount("sam").recordsAvailable());
        assertThrows(IllegalArgumentException.class, () -> data.activitiesOf("sam"));
        assertEquals(List.of("lee", "ann"), data.getOwners());
    }

    private static List<String> names(List<AccountSummary> accounts) {
        List<String> names = new ArrayList<>();
        for (AccountSummary account : accounts) {
            names.add(account.username());
        }
        return names;
    }
}
