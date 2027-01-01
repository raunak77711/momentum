package momentum.controller;

import static momentum.controller.ControllerTestSupport.CLOCK;
import static momentum.controller.ControllerTestSupport.TODAY;
import static momentum.controller.ControllerTestSupport.form;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Path;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.FileHandler;
import momentum.util.SampleData;
import momentum.util.ValidationException;
import momentum.util.Validator;

class AuthControllerTest {

    private static final int FAST = 1_000;

    @TempDir
    Path dataDir;

    private AuthController auth() {
        return new AuthController(new FileHandler(dataDir), CLOCK, FAST);
    }

    @Test
    @DisplayName("TC-AUTH-01 Register, then log in with the same details (new controller = after restart)")
    @TestSpec(input = "Register 'Alice'; log in as '  ALICE ' with a new controller",
            expected = "User 'alice' with first name 'Alice'")
    void registerAndLogin() throws IOException {
        auth().register("Alice Example", "Alice", "password1".toCharArray(), "password1".toCharArray());
        User user = auth().login("  ALICE ", "password1".toCharArray());
        assertEquals("alice", user.getUsername());
        assertEquals("Alice", user.getFirstName());
    }

    @Test
    @DisplayName("TC-AUTH-02 Wrong password and unknown user give the same message")
    @TestSpec(input = "Wrong password; unknown username",
            expected = "Both give \"Incorrect username or password.\"")
    void wrongCredentials() throws IOException {
        auth().register("Alice Example", "alice", "password1".toCharArray(), "password1".toCharArray());
        ValidationException wrong = assertThrows(ValidationException.class,
                () -> auth().login("alice", "password2".toCharArray()));
        ValidationException unknown = assertThrows(ValidationException.class,
                () -> auth().login("nobody", "password1".toCharArray()));
        assertEquals("Incorrect username or password.", wrong.getMessage());
        assertEquals(wrong.getMessage(), unknown.getMessage());
    }

    @Test
    @DisplayName("TC-AUTH-03 Duplicate usernames are refused (case-insensitive)")
    @TestSpec(input = "Register 'alice', then 'ALICE'",
            expected = "Second refused on the username field: already taken")
    void duplicateUsername() throws IOException {
        AuthController auth = auth();
        auth.register("Alice Example", "alice", "password1".toCharArray(), "password1".toCharArray());
        ValidationException e = assertThrows(ValidationException.class, () -> auth.register("Other Alice", "ALICE",
                "password1".toCharArray(), "password1".toCharArray()));
        assertEquals(Validator.FIELD_USERNAME, e.getField());
        assertTrue(e.getMessage().contains("already taken"));
    }

    @Test
    @DisplayName("TC-AUTH-04 Registration reports the first invalid field in form order")
    @TestSpec(input = "Name 'R2D2'; password 'short'",
            expected = "Error on the name field; then on the password field")
    void registrationMessages() {
        AuthController auth = auth();
        assertEquals(Validator.FIELD_DISPLAY_NAME, assertThrows(ValidationException.class,
                () -> auth.register("R2D2", "robot", "password1".toCharArray(), "password1".toCharArray())).getField());
        assertEquals(Validator.FIELD_PASSWORD, assertThrows(ValidationException.class,
                () -> auth.register("Robot", "robot", "short".toCharArray(), "short".toCharArray())).getField());
    }

    @Test
    @DisplayName("TC-AUTH-05 A new account gets categories and sample records exactly once")
    @TestSpec(input = "Register 'sam'; open; remove the samples; open again",
            expected = "6 categories and at least 5 Sample records; none added again on reopening")
    void sampleDataOnce() throws IOException {
        AuthController auth = auth();
        User user = auth.register("Sam Sample", "sam", "password1".toCharArray(), "password1".toCharArray());
        Workspace first = auth.openWorkspace(user);
        assertEquals(SampleData.DEFAULT_CATEGORIES.length, first.getCategories().size());
        int seeded = first.getActivityCount();
        assertTrue(seeded >= 5);
        for (Activity a : first.getActivities()) {
            assertTrue(a.isSample());
        }
        new ActivityController(first, new FileHandler(dataDir), CLOCK).removeSampleRecords();

        Workspace second = auth().openWorkspace(user); // simulated restart
        assertEquals(0, second.getActivityCount());    // not seeded again
    }

    @Test
    @DisplayName("TC-AUTH-06 Each user's records are kept separate")
    @TestSpec(input = "Accounts alice and bob; alice adds 'Alice only'",
            expected = "Bob's records unchanged and without 'Alice only'")
    void dataIsolation() throws IOException {
        AuthController auth = auth();
        User alice = auth.register("Alice Example", "alice", "password1".toCharArray(), "password1".toCharArray());
        User bob = auth.register("Bob Example", "bob", "password1".toCharArray(), "password1".toCharArray());
        Workspace aliceWs = auth.openWorkspace(alice);
        Workspace bobWs = auth.openWorkspace(bob);
        int before = bobWs.getActivityCount();
        new ActivityController(aliceWs, new FileHandler(dataDir), CLOCK).createActivity(
                form("Alice only", aliceWs.getCategories().get(0).getId(), TODAY, 10, ActivityStatus.PLANNED));
        Workspace bobAgain = auth().openWorkspace(bob);
        assertEquals(before, bobAgain.getActivityCount());
        for (Activity a : bobAgain.getActivities()) {
            assertTrue(!a.getTitle().equals("Alice only"));
        }
    }
}
