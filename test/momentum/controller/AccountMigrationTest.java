package momentum.controller;

import static momentum.controller.AdminTestSupport.password;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import momentum.TestSpec;
import momentum.model.Role;
import momentum.model.User;
import momentum.util.LoadReport;
import momentum.util.ValidationException;

/** Upgrading users.csv from the format without roles, and recovering from an interrupted deletion. */
class AccountMigrationTest {

    private static final String OLD_HEADER = "username,displayName,salt,passwordHash,iterations,createdAt";

    @TempDir
    Path dataDir;

    /** Turns the current users.csv into the file the previous version would have written. */
    private String writeOldFormat() throws IOException {
        Path file = dataDir.resolve("users.csv");
        StringBuilder old = new StringBuilder(OLD_HEADER).append("\n");
        List<String> lines = Files.readAllLines(file);
        for (String line : lines.subList(1, lines.size())) {
            String[] cells = line.split(",");
            old.append(String.join(",", cells[1], cells[2], cells[3], cells[4], cells[5], cells[6])).append("\n");
        }
        Files.writeString(file, old.toString());
        Files.deleteIfExists(dataDir.resolve("accounts.properties"));
        return old.toString();
    }

    private List<Path> filesStartingWith(String prefix) throws IOException {
        try (Stream<Path> files = Files.list(dataDir)) {
            return files.filter(file -> file.getFileName().toString().startsWith(prefix)).toList();
        }
    }

    @Test
    @DisplayName("TC-MIG-01 Old accounts become active users, keep their password and records, and the old file is kept")
    @TestSpec(input = "users.csv of the previous version with 'lee' and 'sam'; start the application",
            expected = "Both USER, active, numbered 1 and 2, all other values equal; same password works; 10 records "
                    + "each; users.csv.before-roles-... identical to the old file")
    void migrate() throws IOException {
        AdminTestSupport before = new AdminTestSupport(dataDir);
        User lee = before.addUser("lee");
        before.addUser("sam");
        String records = Files.readString(before.userFile("sam", "activities.csv"));
        String old = writeOldFormat();

        AdminTestSupport app = new AdminTestSupport(dataDir);
        assertFalse(app.auth.checkUsersFile().hasWarnings());
        List<Path> copies = filesStartingWith("users.csv.before-roles-");
        assertEquals(1, copies.size());
        assertEquals(old, Files.readString(copies.get(0)));

        User migrated = app.storedUser("lee");
        assertEquals(1, migrated.getId());
        assertEquals(2, app.storedUser("sam").getId());
        assertEquals(Role.USER, migrated.getRole());
        assertTrue(migrated.isActive());
        assertEquals(lee.getDisplayName(), migrated.getDisplayName());
        assertEquals(lee.getSalt(), migrated.getSalt());
        assertEquals(lee.getPasswordHash(), migrated.getPasswordHash());
        assertEquals(lee.getIterations(), migrated.getIterations());
        assertEquals(lee.getCreatedAt(), migrated.getCreatedAt());
        assertEquals(10, app.auth.openWorkspace(app.auth.login("sam", password())).getActivityCount());
        assertEquals(records, Files.readString(app.userFile("sam", "activities.csv")));
        assertTrue(app.auth.isAdminSetupRequired());
    }

    @Test
    @DisplayName("TC-MIG-02 The upgrade runs once and new accounts continue the numbering")
    @TestSpec(input = "Upgrade, restart twice, register 'ann'", expected = "One copy of the old file; ann has number 3")
    void migrateOnce() throws IOException {
        AdminTestSupport before = new AdminTestSupport(dataDir);
        before.addUser("lee");
        before.addUser("sam");
        writeOldFormat();
        new AdminTestSupport(dataDir).auth.checkUsersFile();
        String upgraded = Files.readString(dataDir.resolve("users.csv"));
        new AdminTestSupport(dataDir).auth.checkUsersFile();
        assertEquals(upgraded, Files.readString(dataDir.resolve("users.csv")));
        assertEquals(3, new AdminTestSupport(dataDir).addUser("ann").getId());
        assertEquals(1, filesStartingWith("users.csv.before-roles-").size());
    }

    @Test
    @DisplayName("TC-MIG-03 If the upgrade cannot be saved, the old accounts still work")
    @TestSpec(input = "Old users.csv; the folder for the copy and the new file cannot be written (users.csv is locked)",
            expected = "Old file unchanged, or complete new file; 'sam' can sign in")
    void migrationCannotSave() throws IOException {
        AdminTestSupport before = new AdminTestSupport(dataDir);
        before.addUser("sam");
        String old = writeOldFormat();
        Path file = dataDir.resolve("users.csv");
        AdminTestSupport app = new AdminTestSupport(dataDir);
        file.toFile().setReadOnly(); // on Windows a read-only file cannot be replaced
        try {
            app.auth.checkUsersFile();
            String now = Files.readString(file);
            assertTrue(now.equals(old) || now.startsWith("id,username"), "the file is one of the two complete versions");
            assertEquals("sam", app.auth.login("sam", password()).getUsername());
        } finally {
            file.toFile().setWritable(true);
        }
    }

    @Test
    @DisplayName("TC-MIG-04 A damaged role or status never gives more rights")
    @TestSpec(input = "Hand-edited users.csv: role 'SUPER' and status 'maybe'",
            expected = "Read as an ordinary, deactivated account with two warnings; a copy of the file is kept")
    void damagedRole() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        Path file = dataDir.resolve("users.csv");
        Files.writeString(file, Files.readString(file).replace(",USER,ACTIVE", ",SUPER,maybe"));
        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        LoadReport report = restarted.auth.checkUsersFile();
        assertTrue(report.summary().contains("unknown role"));
        assertTrue(report.summary().contains("unknown status"));
        assertEquals(Role.USER, restarted.auth.getAccounts().find("sam").getRole());
        assertThrows(ValidationException.class, () -> restarted.auth.login("sam", password()));
        assertEquals(1, filesStartingWith("users.csv.damaged-").size());
    }

    @Test
    @DisplayName("TC-MIG-05 A deletion that was interrupted is finished or reversed at the next start")
    @TestSpec(input = "Folders '~deleted-sam' (account still exists) and '~deleted-gone' (account removed); restart",
            expected = "Sam's records are back; the other folder is removed")
    void interruptedDeletion() throws IOException {
        AdminTestSupport app = new AdminTestSupport(dataDir);
        app.addUser("sam");
        Path users = dataDir.resolve("users");
        Files.move(users.resolve("sam"), users.resolve("~deleted-sam"));
        Files.createDirectories(users.resolve("~deleted-gone"));
        Files.writeString(users.resolve("~deleted-gone").resolve("activities.csv"), "leftover");

        AdminTestSupport restarted = new AdminTestSupport(dataDir);
        restarted.auth.checkUsersFile();
        assertEquals(10, restarted.stored("sam").getActivityCount());
        List<String> folders = new ArrayList<>();
        try (Stream<Path> dirs = Files.list(users)) {
            dirs.forEach(dir -> folders.add(dir.getFileName().toString()));
        }
        assertEquals(List.of("sam"), folders);
        assertNotNull(restarted.storedUser("sam"));
    }
}
