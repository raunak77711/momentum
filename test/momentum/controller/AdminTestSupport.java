package momentum.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import momentum.model.ActivityStatus;
import momentum.model.AuditEntry;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.FileHandler;

/**
 * One running application on a temporary data folder, connected as NavigationController does
 * it (the access policy is switched on), but with few hashing iterations so tests are quick.
 */
final class AdminTestSupport {

    static final String PASSWORD = "password1";
    private static final int FAST = 1_000;

    final Path dataDir;
    final FileHandler files;
    final AuthController auth;

    /** Creating a second one on the same folder is the same as restarting the application. */
    AdminTestSupport(Path dataDir) {
        this.dataDir = dataDir;
        files = new FileHandler(dataDir);
        auth = new AuthController(files, ControllerTestSupport.CLOCK, FAST);
        files.setAccessPolicy(auth.getAuthorization());
    }

    static char[] password() {
        return PASSWORD.toCharArray();
    }

    /** Registers a user, opens the workspace (which adds the sample records) and logs out. */
    User addUser(String username) throws IOException {
        User user = register(username);
        auth.logout();
        return user;
    }

    /** Registers a user and stays signed in. */
    User register(String username) throws IOException {
        User user = auth.register("Test User", username, password(), password());
        auth.openWorkspace(user);
        return user;
    }

    /** Sets up the administrator "boss" with the code from the file, and stays signed in. */
    User setUpAdmin() throws IOException {
        return auth.setUpAdministrator(readCode(auth.beginAdminSetup()), "The Boss", "boss", password(), password());
    }

    static String readCode(Path codeFile) throws IOException {
        String text = Files.readString(codeFile, StandardCharsets.UTF_8);
        return text.substring(text.indexOf(": ") + 2, text.indexOf(": ") + 16);
    }

    /** The console's data for the signed-in administrator. */
    AdminData openConsole() throws IOException {
        AdminData data = new AdminData(auth, files, ControllerTestSupport.CLOCK);
        data.loadAll();
        return data;
    }

    /** What is stored on disk for one account, read without any access policy. */
    Workspace stored(String username) throws IOException {
        FileHandler reader = new FileHandler(dataDir);
        Workspace workspace = new Workspace(storedUser(username));
        reader.loadWorkspace(workspace, new momentum.util.LoadReport());
        return workspace;
    }

    User storedUser(String username) throws IOException {
        for (User user : new FileHandler(dataDir).loadUsers(new momentum.util.LoadReport())) {
            if (user.getUsername().equals(username)) {
                return user;
            }
        }
        return null;
    }

    List<AuditEntry> storedAudit() throws IOException {
        return new FileHandler(dataDir).loadAuditLog(new momentum.util.LoadReport());
    }

    AuditEntry lastAudit() throws IOException {
        List<AuditEntry> entries = storedAudit();
        return entries.get(entries.size() - 1);
    }

    /** Makes a data file impossible to read or replace by putting a folder in its place. */
    static void block(Path file) throws IOException {
        Files.deleteIfExists(file);
        Files.createDirectories(file.resolve("blocked"));
    }

    Path userFile(String username, String name) {
        return dataDir.resolve("users").resolve(username).resolve(name);
    }

    static ActivityForm record(Workspace workspace, String title, int minutes, ActivityStatus status) {
        return ControllerTestSupport.form(title, workspace.getCategories().get(0).getId(),
                ControllerTestSupport.TODAY, minutes, status);
    }
}
