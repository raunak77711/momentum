package momentum.controller;

import static momentum.controller.AdminTestSupport.PASSWORD;
import static momentum.controller.AdminTestSupport.password;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Role;
import momentum.model.User;
import momentum.util.AuthorizationException;
import momentum.util.ValidationException;
import momentum.util.Validator;

/** Administrator set-up, the two separate sign-ins and logging out. */
class AdminSignInTest {

    @TempDir
    Path dataDir;

    @Test
    @DisplayName("TC-ADM-01 Public registration always creates an ordinary user account")
    @TestSpec(input = "Register 'sam', then the username 'admin'",
            expected = "Both stored with role USER; neither may do administrator operations")
    void registrationCreatesUsersOnly() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.register("sam");
        app.register("admin");
        assertEquals(Role.USER, app.storedUser("sam").getRole());
        assertEquals(Role.USER, app.storedUser("admin").getRole());
        assertThrows(AuthorizationException.class, () -> app.auth.getAuthorization().requireAdmin());
        assertTrue(app.auth.isAdminSetupRequired());
    }

    @Test
    @DisplayName("TC-ADM-02 The first administrator is set up with the one-time code from the data folder")
    @TestSpec(input = "Start the set-up, type the code from admin-setup-code.txt in lower case without dashes",
            expected = "Account 'boss' stored with role ADMIN and a hash; signed in; code file deleted; set-up logged")
    void setUpWithCode() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        Path codeFile = app.auth.beginAdminSetup();
        String typed = AdminTestSupport.readCode(codeFile).toLowerCase().replace("-", "");
        app.auth.setUpAdministrator(typed, "The Boss", "boss", password(), password());

        User stored = app.storedUser("boss");
        assertEquals(Role.ADMIN, stored.getRole());
        assertNotEquals(PASSWORD, stored.getPasswordHash());
        assertTrue(app.auth.getAuthorization().isAdmin());
        assertFalse(Files.exists(codeFile));
        assertFalse(app.auth.isAdminSetupRequired());
        assertEquals(Action.ADMIN_SET_UP, app.lastAudit().action());
    }

    @Test
    @DisplayName("TC-ADM-03 A wrong or outdated set-up code creates nothing")
    @TestSpec(input = "Set up with 'AAAA-AAAA-AAAA'; with a code after Back; with the code of an earlier attempt",
            expected = "Each refused on the setup code field; no account stored")
    void wrongCode() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        String first = AdminTestSupport.readCode(app.auth.beginAdminSetup());
        assertCodeRefused(app, "AAAA-AAAA-AAAA");
        app.auth.cancelAdminSetup();
        assertCodeRefused(app, first);
        app.auth.beginAdminSetup(); // a new code replaces the first one
        assertCodeRefused(app, first);
        assertNull(app.storedUser("boss"));
    }

    private static void assertCodeRefused(AdminTestSupport app, String code) {
        ValidationException e = assertThrows(ValidationException.class,
                () -> app.auth.setUpAdministrator(code, "The Boss", "boss", password(), password()));
        assertEquals(Validator.FIELD_SETUP_CODE, e.getField());
    }

    @Test
    @DisplayName("TC-ADM-04 A second administrator cannot be set up")
    @TestSpec(input = "Set up 'boss'; start the set-up again after a restart",
            expected = "AuthorizationException \"This computer already has an administrator.\"; no code file")
    void onlyOneSetup() throws IOException {
        new AdminTestSupport(dataDir).setUpAdmin();
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        AuthorizationException e = assertThrows(AuthorizationException.class, () -> restarted.auth.beginAdminSetup());
        assertEquals("This computer already has an administrator.", e.getMessage());
        assertFalse(Files.exists(restarted.files.getSetupCodeFile()));
    }

    @Test
    @DisplayName("TC-ADM-05 An administrator signs in through the administrator login")
    @TestSpec(input = "After a restart: administrator login ' BOSS ' with the right password",
            expected = "Signed in as 'boss' with administrator rights; sign-in logged as Success")
    void adminLogin() throws IOException {
        new AdminTestSupport(dataDir).setUpAdmin();
        AdminTestSupport app = new AdminTestSupport(dataDir);
        assertFalse(app.auth.getAuthorization().isAdmin());
        assertEquals("boss", app.auth.loginAdmin(" BOSS ", password()).getUsername());
        assertTrue(app.auth.getAuthorization().isAdmin());
        assertEquals(Action.SIGN_IN, app.lastAudit().action());
        assertEquals(Outcome.SUCCESS, app.lastAudit().outcome());
    }

    @Test
    @DisplayName("TC-ADM-06 Wrong administrator credentials are refused with one message")
    @TestSpec(input = "'boss' with a wrong password; unknown username 'secret-typed-here'; empty fields",
            expected = "Same message for both; not signed in; logged as Denied; the unknown text is not in the log")
    void invalidAdminCredentials() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.setUpAdmin();
        app.auth.logout();
        ValidationException wrong = assertThrows(ValidationException.class,
                () -> app.auth.loginAdmin("boss", "password2".toCharArray()));
        assertEquals("Incorrect administrator username or password.", wrong.getMessage());
        assertEquals("boss", app.lastAudit().administrator());
        assertEquals(Outcome.DENIED, app.lastAudit().outcome());
        ValidationException unknown = assertThrows(ValidationException.class,
                () -> app.auth.loginAdmin("secret-typed-here", password()));
        assertEquals(wrong.getMessage(), unknown.getMessage());
        assertEquals("unknown", app.lastAudit().administrator());
        assertThrows(ValidationException.class, () -> app.auth.loginAdmin("  ", password()));
        assertThrows(ValidationException.class, () -> app.auth.loginAdmin("boss", new char[0]));
        assertFalse(app.auth.getAuthorization().isAdmin());
        assertFalse(Files.readString(dataDir.resolve("audit-log.csv")).contains("secret"));
    }

    @Test
    @DisplayName("TC-ADM-07 An ordinary user cannot use the administrator login")
    @TestSpec(input = "'sam' (USER) with the right password on the administrator login",
            expected = "\"This account does not have administrator access...\"; not signed in; logged as Denied")
    void userOnAdminLogin() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        ValidationException e = assertThrows(ValidationException.class, () -> app.auth.loginAdmin("sam", password()));
        assertTrue(e.getMessage().startsWith("This account does not have administrator access."));
        assertThrows(AuthorizationException.class, () -> app.auth.getAuthorization().requireAdmin());
        assertEquals(Outcome.DENIED, app.lastAudit().outcome());
        assertEquals("account:sam", app.lastAudit().target());
    }

    @Test
    @DisplayName("TC-ADM-08 An administrator is sent to the administrator login by the user login")
    @TestSpec(input = "'boss' (ADMIN) with the right password on the user login",
            expected = "\"This is an administrator account. Use Admin Login to sign in.\"; not signed in")
    void adminOnUserLogin() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.setUpAdmin();
        app.auth.logout();
        ValidationException e = assertThrows(ValidationException.class, () -> app.auth.login("boss", password()));
        assertEquals("This is an administrator account. Use Admin Login to sign in.", e.getMessage());
        assertFalse(app.auth.getAuthorization().isAdmin());
    }

    @Test
    @DisplayName("TC-ADM-09 Logging out ends the administrator's rights at once")
    @TestSpec(input = "Open the console, log out, then use the console's objects that are still in memory",
            expected = "AuthorizationException for reading, changing and saving; sign-out logged")
    void logoutClearsSession() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        app.setUpAdmin();
        AdminData console = app.openConsole();
        ActivityController samRecords = console.activitiesOf("sam");
        int id = samRecords.getAllActivities().get(0).getId();
        app.auth.logout();

        assertEquals(Action.SIGN_OUT, app.lastAudit().action());
        assertThrows(AuthorizationException.class, console::getAllRecords);
        assertThrows(AuthorizationException.class, () -> samRecords.deleteActivity(id));
        assertThrows(AuthorizationException.class, () -> app.auth.openWorkspace(app.storedUser("sam")));
        assertTrue(app.stored("sam").findActivity(id) != null);
    }

    @Test
    @DisplayName("TC-ADM-10 No password or hash is written anywhere except the hash in users.csv")
    @TestSpec(input = "Set up an administrator, fail and succeed to sign in, change data; search all files",
            expected = "The password is in no file; the hash and salt are only in users.csv")
    void secretsStayOut() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        app.setUpAdmin();
        app.openConsole().categoriesOf("sam").addCategory("Music");
        app.auth.logout();
        assertThrows(ValidationException.class, () -> app.auth.loginAdmin("boss", "password2".toCharArray()));
        User admin = app.storedUser("boss");
        List<Path> all;
        try (Stream<Path> paths = Files.walk(dataDir)) {
            all = paths.filter(Files::isRegularFile).toList();
        }
        for (Path file : all) {
            String text = Files.readString(file, StandardCharsets.UTF_8);
            assertFalse(text.contains(PASSWORD) || text.contains("password2"), file.toString());
            if (!file.getFileName().toString().equals("users.csv")) {
                assertFalse(text.contains(admin.getPasswordHash()) || text.contains(admin.getSalt()), file.toString());
            }
        }
    }

    @Test
    @DisplayName("TC-ADM-11 The set-up is refused while the accounts file is damaged")
    @TestSpec(input = "users.csv with one unreadable row (it could be the administrator); start the set-up",
            expected = "AuthorizationException asking to restore the file; no code file")
    void noSetupWithDamagedAccounts() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.setUpAdmin();
        Path users = dataDir.resolve("users.csv");
        Files.writeString(users, Files.readString(users).replace("2026-12-22T", "not a date "));
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        assertTrue(restarted.auth.checkUsersFile().hasWarnings());
        AuthorizationException e = assertThrows(AuthorizationException.class, () -> restarted.auth.beginAdminSetup());
        assertTrue(e.getMessage().contains("Restore users.csv"));
        assertFalse(Files.exists(restarted.files.getSetupCodeFile()));
    }
}
