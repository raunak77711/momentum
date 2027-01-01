package momentum.util;

import java.io.IOException;
import java.io.Reader;
import java.io.StringWriter;
import java.nio.charset.CharacterCodingException;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.AtomicMoveNotSupportedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Set;
import java.util.stream.Stream;

import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.AuditEntry;
import momentum.model.Category;
import momentum.model.Goal;
import momentum.model.Milestone;
import momentum.model.Priority;
import momentum.model.Role;
import momentum.model.User;
import momentum.model.Workspace;

/**
 * Reads and writes all application data as UTF-8 CSV files. Views never call this class;
 * only controllers do.
 * <pre>
 * data/
 *   users.csv                     accounts (number, username, name, salt, PBKDF2 hash, role, status ...)
 *   accounts.properties           the next account number
 *   audit-log.csv                 what administrators did
 *   settings.properties           app preferences (theme, last username)
 *   backups/                      zip files made in the Admin Console
 *   users/&lt;username&gt;/
 *     activities.csv  categories.csv  goals.csv  milestones.csv
 *     recent.csv                  ids in the recent-activity queue, oldest first
 *     meta.properties             next ids and the "sample data already added" flag
 * </pre>
 * Each user has a separate folder, which keeps personal records apart. The running
 * application installs an {@link AccessPolicy}, which is asked before a user's folder is
 * read, saved or deleted. (Tests and tools that inspect the files do without one.)
 * <p>
 * <b>Safe replacement:</b> a file is never overwritten in place. The new content is written
 * to a temporary file in the same folder, which is then moved over the old file. If the app
 * stops half-way, the previous file is still complete.
 * <p>
 * <b>Damaged data:</b> a missing or empty file means "no records yet". A row that cannot be
 * read is skipped and reported, and a copy of the original file is kept before anything
 * is saved over it.
 */
public class FileHandler {

    static final String USERS_FILE = "users.csv";
    static final String ACCOUNTS_META_FILE = "accounts.properties";
    static final String AUDIT_FILE = "audit-log.csv";
    static final String SETUP_CODE_FILE = "admin-setup-code.txt";
    static final String SETTINGS_FILE = "settings.properties";
    static final String ACTIVITIES_FILE = "activities.csv";
    static final String CATEGORIES_FILE = "categories.csv";
    static final String GOALS_FILE = "goals.csv";
    static final String MILESTONES_FILE = "milestones.csv";
    static final String RECENT_FILE = "recent.csv";
    static final String META_FILE = "meta.properties";

    static final String[] USER_HEADER = {"id", "username", "displayName", "salt", "passwordHash", "iterations",
        "createdAt", "role", "status"};
    /** The format used before accounts had a number, a role and a status. */
    static final String[] OLD_USER_HEADER = {"username", "displayName", "salt", "passwordHash", "iterations", "createdAt"};
    static final String[] AUDIT_HEADER = {"timestamp", "administrator", "action", "target", "outcome"};
    static final String[] CATEGORY_HEADER = {"id", "name"};
    static final String[] ACTIVITY_HEADER = {"id", "title", "description", "categoryId", "date",
        "durationMinutes", "priority", "status", "goalId", "createdAt", "sample"};
    static final String[] GOAL_HEADER = {"id", "title", "description", "targetDate", "createdAt", "sample"};
    static final String[] MILESTONE_HEADER = {"goalId", "position", "id", "title", "completed"};
    static final String[] RECENT_HEADER = {"activityId"};

    private static final String ACTIVE = "ACTIVE";
    private static final String INACTIVE = "INACTIVE";
    /** Starts the name of a folder whose account is being deleted; no username can contain it. */
    private static final String DELETED_PREFIX = "~deleted-";
    private static final String RECOVERED_CATEGORY = "Recovered";
    private static final DateTimeFormatter BACKUP_STAMP = DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss");

    private final Path dataDir;
    private final Set<Path> backedUpThisSession = new HashSet<>();
    private AccessPolicy accessPolicy;

    public FileHandler(Path dataDir) {
        this.dataDir = dataDir.toAbsolutePath().normalize();
    }

    /**
     * The data folder: "data" inside the folder the app was started from, unless the
     * system property momentum.data.dir points somewhere else. No absolute paths are hard-coded.
     */
    public static Path defaultDataDir() {
        String custom = System.getProperty("momentum.data.dir");
        return Paths.get(custom == null || custom.isBlank() ? "data" : custom).toAbsolutePath().normalize();
    }

    public Path getDataDir() {
        return dataDir;
    }

    /** From now on, private files are only touched when this policy allows it. */
    public void setAccessPolicy(AccessPolicy accessPolicy) {
        this.accessPolicy = accessPolicy;
    }

    /**
     * The folder of one account. A name that would lead outside the users folder (such as
     * "../other", typed into users.csv by hand) is refused.
     */
    public Path getUserDir(String username) {
        Path users = dataDir.resolve("users");
        Path dir = users.resolve(username).normalize();
        if (!users.equals(dir.getParent())) {
            throw new IllegalArgumentException("Not a valid account folder: " + username);
        }
        return dir;
    }

    /**
     * The folder name Windows really uses for a username: it ignores dots at the end, so "sam."
     * and "sam" would share one folder. Two accounts may therefore never have the same value.
     */
    public static String folderName(String username) {
        return username.replaceAll("\\.+$", "");
    }

    /** The account's folder, after checking that the signed-in user may use it. */
    private Path openUserDir(String username) {
        if (accessPolicy != null) {
            accessPolicy.checkUserData(username);
        }
        return getUserDir(username);
    }

    private void requireAdministration() {
        if (accessPolicy != null) {
            accessPolicy.checkAdministration();
        }
    }

    // ================================================================ users

    /**
     * Reads the accounts. A file from before roles existed is recognised by its six columns:
     * its accounts become active ordinary users, numbered in the order they were registered.
     */
    public List<User> loadUsers(LoadReport report) throws IOException {
        Path file = dataDir.resolve(USERS_FILE);
        List<List<String>> all = parseFile(file, report);
        boolean oldFormat = isOldUsersFormat(all);
        List<User> users = new ArrayList<>();
        Set<String> usernames = new HashSet<>();
        Set<Integer> ids = new HashSet<>();
        int record = 0;
        for (List<String> row : validRows(all, oldFormat ? OLD_USER_HEADER : USER_HEADER, file, report)) {
            record++;
            try {
                User user = oldFormat ? readAccount(row, 0).withId(record) : readNumberedAccount(row, record, report);
                getUserDir(user.getUsername()); // refuses an empty name and one that leads elsewhere
                if (!usernames.add(folderName(user.getUsername()))) {
                    throw new IllegalArgumentException("repeated username");
                }
                if (!ids.add(user.getId())) {
                    throw new IllegalArgumentException("repeated account number " + user.getId());
                }
                users.add(user);
            } catch (IllegalArgumentException | DateTimeParseException e) {
                skipRow(file, record, e, report);
            }
        }
        return users;
    }

    /** The six values that every version of the file has, starting at column {@code first}. */
    private static User readAccount(List<String> row, int first) {
        return new User(row.get(first).trim().toLowerCase(Locale.ROOT), row.get(first + 1), row.get(first + 2),
                row.get(first + 3), Integer.parseInt(row.get(first + 4).trim()),
                LocalDateTime.parse(row.get(first + 5).trim()));
    }

    /**
     * Reads a row with number, role and status. An unreadable role or status never gives more
     * rights than were stored: the account is then an ordinary user, or deactivated.
     */
    private User readNumberedAccount(List<String> row, int record, LoadReport report) throws IOException {
        User account = readAccount(row, 1);
        Role role = Role.USER;
        try {
            role = Role.fromText(row.get(7));
        } catch (IllegalArgumentException e) {
            report.addWarning(USERS_FILE + " record " + record + " has an unknown role and is treated as a user.");
            backupDamagedFile(dataDir.resolve(USERS_FILE), report);
        }
        boolean active = ACTIVE.equalsIgnoreCase(row.get(8).trim());
        if (!active && !INACTIVE.equalsIgnoreCase(row.get(8).trim())) {
            report.addWarning(USERS_FILE + " record " + record + " has an unknown status and is treated as deactivated.");
            backupDamagedFile(dataDir.resolve(USERS_FILE), report);
        }
        return new User(Integer.parseInt(row.get(0).trim()), account.getUsername(), account.getDisplayName(),
                account.getSalt(), account.getPasswordHash(), account.getIterations(), account.getCreatedAt(),
                role, active);
    }

    /** Saves the accounts. The last file in the old format is copied first and kept. */
    public void saveUsers(List<User> users) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (User user : users) {
            rows.add(List.of(String.valueOf(user.getId()), user.getUsername(), user.getDisplayName(), user.getSalt(),
                    user.getPasswordHash(), String.valueOf(user.getIterations()), user.getCreatedAt().toString(),
                    user.getRole().name(), user.isActive() ? ACTIVE : INACTIVE));
        }
        Path file = dataDir.resolve(USERS_FILE);
        if (usersNeedMigration()) {
            Files.copy(file, file.resolveSibling(USERS_FILE + ".before-roles-" + stamp()),
                    StandardCopyOption.REPLACE_EXISTING);
        }
        writeTable(file, USER_HEADER, rows);
    }

    /** True when users.csv is still in the format without number, role and status. */
    public boolean usersNeedMigration() throws IOException {
        return isOldUsersFormat(parseFile(dataDir.resolve(USERS_FILE), new LoadReport()));
    }

    private static boolean isOldUsersFormat(List<List<String>> rows) {
        return !rows.isEmpty() && rows.get(0).size() == OLD_USER_HEADER.length;
    }

    /** The next account number, saved separately so the number of a deleted account is not used again. */
    public int loadNextUserId() throws IOException {
        return intProperty(readProperties(dataDir.resolve(ACCOUNTS_META_FILE), new LoadReport()), "nextUserId");
    }

    public void saveNextUserId(int nextUserId) throws IOException {
        Properties meta = new Properties();
        meta.setProperty("nextUserId", String.valueOf(nextUserId));
        writeProperties(dataDir.resolve(ACCOUNTS_META_FILE), meta, "Momentum account counter");
    }

    // ================================================================ deleting an account's records

    /**
     * First step of deleting an account: renames its folder, which is quick and can be undone.
     * The files are only removed after the account itself is gone from users.csv, so a failure
     * in between never leaves an account without its records.
     */
    public void setAsideUserData(String username) throws IOException {
        requireAdministration();
        Path dir = getUserDir(username);
        if (Files.exists(dir)) {
            Path aside = deletedDir(username);
            deleteFolder(aside); // left over from an earlier deletion that could not finish
            moveIntoPlace(dir, aside);
        }
    }

    /** Reverses {@link #setAsideUserData}, because the account could not be deleted. */
    public void restoreUserData(String username) throws IOException {
        requireAdministration();
        if (Files.exists(deletedDir(username))) {
            moveIntoPlace(deletedDir(username), getUserDir(username));
        }
    }

    /** Last step of deleting an account: removes the files that were set aside. */
    public void discardUserData(String username) throws IOException {
        requireAdministration();
        deleteFolder(deletedDir(username));
    }

    /**
     * Tidies up if Momentum was closed in the middle of a deletion: the folder goes back when
     * the account still exists, and is removed when the account is gone.
     */
    public void finishInterruptedDeletions(Set<String> usernames) throws IOException {
        Path users = dataDir.resolve("users");
        if (!Files.isDirectory(users)) {
            return;
        }
        List<Path> unfinished = new ArrayList<>();
        try (Stream<Path> dirs = Files.list(users)) {
            dirs.filter(dir -> dir.getFileName().toString().startsWith(DELETED_PREFIX)).forEach(unfinished::add);
        }
        for (Path dir : unfinished) {
            String username = dir.getFileName().toString().substring(DELETED_PREFIX.length());
            if (usernames.contains(username) && !Files.exists(getUserDir(username))) {
                moveIntoPlace(dir, getUserDir(username));
            } else if (!usernames.contains(username)) {
                deleteFolder(dir);
            }
        }
    }

    private Path deletedDir(String username) {
        return getUserDir(username).resolveSibling(DELETED_PREFIX + username);
    }

    private static void deleteFolder(Path dir) throws IOException {
        if (!Files.exists(dir)) {
            return;
        }
        List<Path> contents = new ArrayList<>();
        try (Stream<Path> paths = Files.walk(dir)) {
            paths.forEach(contents::add); // a folder comes before what is inside it
        }
        for (int i = contents.size() - 1; i >= 0; i--) {
            Files.deleteIfExists(contents.get(i));
        }
    }

    // ================================================================ audit log, setup code, backup

    public List<AuditEntry> loadAuditLog(LoadReport report) throws IOException {
        Path file = dataDir.resolve(AUDIT_FILE);
        List<AuditEntry> entries = new ArrayList<>();
        int record = 0;
        for (List<String> row : readTable(file, AUDIT_HEADER, report)) {
            record++;
            try {
                entries.add(new AuditEntry(LocalDateTime.parse(row.get(0).trim()), row.get(1),
                        AuditEntry.Action.fromText(row.get(2)), row.get(3), AuditEntry.Outcome.fromText(row.get(4))));
            } catch (IllegalArgumentException | DateTimeParseException e) {
                skipRow(file, record, e, report);
            }
        }
        return entries;
    }

    public void saveAuditLog(List<AuditEntry> entries) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (AuditEntry entry : entries) {
            rows.add(List.of(entry.timestamp().toString(), entry.administrator(), entry.action().name(),
                    entry.target(), entry.outcome().name()));
        }
        writeTable(dataDir.resolve(AUDIT_FILE), AUDIT_HEADER, rows);
    }

    /** Where the one-time administrator setup code is written. */
    public Path getSetupCodeFile() {
        return dataDir.resolve(SETUP_CODE_FILE);
    }

    public void saveSetupCode(String code) throws IOException {
        writeAtomically(getSetupCodeFile(), "Momentum administrator setup code: " + code + System.lineSeparator()
                + "It works once and only until Momentum is closed. This file is deleted after use."
                + System.lineSeparator());
    }

    public void deleteSetupCode() throws IOException {
        Files.deleteIfExists(getSetupCodeFile());
    }

    /** Copies all data into data/backups/momentum-backup-(time).zip and returns that file. */
    public Path createBackup() throws IOException {
        requireAdministration();
        Path target = dataDir.resolve(DataBackup.FOLDER).resolve("momentum-backup-" + stamp() + ".zip");
        DataBackup.create(dataDir, target, SETUP_CODE_FILE);
        return target;
    }

    // ================================================================ workspace: load

    /** Fills an empty Workspace with everything saved for its user. */
    public void loadWorkspace(Workspace workspace, LoadReport report) throws IOException {
        Path dir = openUserDir(workspace.getUser().getUsername());
        Properties meta = readProperties(dir.resolve(META_FILE), report);

        loadCategories(workspace, dir.resolve(CATEGORIES_FILE), report);
        loadGoals(workspace, dir.resolve(GOALS_FILE), dir.resolve(MILESTONES_FILE), report);
        loadActivities(workspace, dir.resolve(ACTIVITIES_FILE), report);
        loadRecentQueue(workspace, dir.resolve(RECENT_FILE), report);

        workspace.setSampleDataSeeded(Boolean.parseBoolean(meta.getProperty("sampleDataSeeded", "false")));
        workspace.restoreCounters(intProperty(meta, "nextActivityId"), intProperty(meta, "nextCategoryId"),
                intProperty(meta, "nextGoalId"), intProperty(meta, "nextMilestoneId"));
    }

    private void loadCategories(Workspace workspace, Path file, LoadReport report) throws IOException {
        Set<Integer> ids = new HashSet<>();
        int record = 0;
        for (List<String> row : readTable(file, CATEGORY_HEADER, report)) {
            record++;
            try {
                int id = Integer.parseInt(row.get(0).trim());
                String name = Validator.validateCategoryName(row.get(1));
                if (!ids.add(id) || workspace.isCategoryNameTaken(name)) {
                    throw new IllegalArgumentException("repeated category id or name");
                }
                workspace.addCategory(new Category(id, name));
            } catch (IllegalArgumentException e) {
                skipRow(file, record, e, report);
            }
        }
    }

    private void loadGoals(Workspace workspace, Path goalsFile, Path milestonesFile, LoadReport report)
            throws IOException {
        Map<Integer, Goal> goalsById = new HashMap<>();
        int record = 0;
        for (List<String> row : readTable(goalsFile, GOAL_HEADER, report)) {
            record++;
            try {
                int id = Integer.parseInt(row.get(0).trim());
                if (goalsById.containsKey(id)) {
                    throw new IllegalArgumentException("repeated goal id " + id);
                }
                Goal goal = new Goal(id, Validator.validateGoalTitle(row.get(1)), row.get(2),
                        LocalDate.parse(row.get(3).trim()), LocalDateTime.parse(row.get(4).trim()),
                        Boolean.parseBoolean(row.get(5).trim()));
                goalsById.put(id, goal);
            } catch (IllegalArgumentException | DateTimeParseException e) {
                skipRow(goalsFile, record, e, report);
            }
        }

        // Milestones are stored one per row with their position; group them per goal,
        // order each group by position, then append them to the goal's LinkedList.
        Map<Integer, List<int[]>> positions = new HashMap<>();
        Map<Integer, Milestone> milestonesById = new HashMap<>();
        record = 0;
        for (List<String> row : readTable(milestonesFile, MILESTONE_HEADER, report)) {
            record++;
            try {
                int goalId = Integer.parseInt(row.get(0).trim());
                int position = Integer.parseInt(row.get(1).trim());
                int id = Integer.parseInt(row.get(2).trim());
                if (!goalsById.containsKey(goalId)) {
                    throw new IllegalArgumentException("goal " + goalId + " does not exist");
                }
                if (milestonesById.containsKey(id)) {
                    throw new IllegalArgumentException("repeated milestone id " + id);
                }
                milestonesById.put(id, new Milestone(id, Validator.validateMilestoneTitle(row.get(3)),
                        Boolean.parseBoolean(row.get(4).trim())));
                positions.computeIfAbsent(goalId, key -> new ArrayList<>()).add(new int[] {position, id});
            } catch (IllegalArgumentException e) {
                skipRow(milestonesFile, record, e, report);
            }
        }
        for (Goal goal : goalsById.values()) {
            List<int[]> entries = positions.getOrDefault(goal.getId(), new ArrayList<>());
            for (int[] entry : SortUtil.mergeSort(entries, (a, b) -> Integer.compare(a[0], b[0]))) {
                goal.addMilestone(milestonesById.get(entry[1]));
            }
        }
        // keep the goals in the order they were saved (ascending id)
        List<Goal> ordered = SortUtil.mergeSort(new ArrayList<>(goalsById.values()),
                (a, b) -> Integer.compare(a.getId(), b.getId()));
        for (Goal goal : ordered) {
            workspace.addGoal(goal);
        }
    }

    private void loadActivities(Workspace workspace, Path file, LoadReport report) throws IOException {
        Set<Integer> ids = new HashSet<>();
        int record = 0;
        for (List<String> row : readTable(file, ACTIVITY_HEADER, report)) {
            record++;
            try {
                int id = Integer.parseInt(row.get(0).trim());
                if (!ids.add(id)) {
                    throw new IllegalArgumentException("repeated activity id " + id);
                }
                String title = Validator.validateTitle(row.get(1));
                int categoryId = Integer.parseInt(row.get(3).trim());
                LocalDate date = LocalDate.parse(row.get(4).trim());
                int minutes = Integer.parseInt(row.get(5).trim());
                if (minutes < 0) {
                    throw new IllegalArgumentException("negative duration");
                }
                Priority priority = Priority.fromText(row.get(6));
                ActivityStatus status = ActivityStatus.fromText(row.get(7));
                int goalId = Integer.parseInt(row.get(8).trim());
                LocalDateTime createdAt = LocalDateTime.parse(row.get(9).trim());
                boolean sample = Boolean.parseBoolean(row.get(10).trim());

                if (workspace.findCategory(categoryId) == null) {
                    categoryId = recoveredCategory(workspace, report).getId();
                    report.addWarning("Activity \u201C" + title + "\u201D pointed to a missing category and was "
                            + "moved to \u201C" + RECOVERED_CATEGORY + "\u201D.");
                }
                if (goalId != Activity.NO_GOAL && workspace.findGoal(goalId) == null) {
                    goalId = Activity.NO_GOAL;
                }
                workspace.loadActivity(new Activity(id, title, row.get(2), categoryId, date, minutes,
                        priority, status, goalId, createdAt, sample));
            } catch (IllegalArgumentException | DateTimeParseException e) {
                skipRow(file, record, e, report);
            }
        }
    }

    private void loadRecentQueue(Workspace workspace, Path file, LoadReport report) throws IOException {
        if (!Files.exists(file)) {
            workspace.getRecentActivities().rebuild(workspace.getActivities());
            return;
        }
        List<Activity> oldestFirst = new ArrayList<>();
        boolean complete = true;
        for (List<String> row : readTable(file, RECENT_HEADER, report)) {
            try {
                Activity activity = workspace.findActivity(Integer.parseInt(row.get(0).trim()));
                if (activity == null || oldestFirst.contains(activity)) {
                    complete = false;
                } else {
                    oldestFirst.add(activity);
                }
            } catch (NumberFormatException e) {
                complete = false;
            }
        }
        if (complete) {
            workspace.getRecentActivities().restore(oldestFirst);
        } else {
            // the saved queue no longer matches the records: rebuild it from creation times
            workspace.getRecentActivities().rebuild(workspace.getActivities());
        }
    }

    private Category recoveredCategory(Workspace workspace, LoadReport report) {
        Category existing = workspace.findCategoryByName(RECOVERED_CATEGORY);
        if (existing != null) {
            return existing;
        }
        Category created = new Category(workspace.takeNextCategoryId(), RECOVERED_CATEGORY);
        workspace.addCategory(created);
        return created;
    }

    // ================================================================ workspace: save

    /** Saves activities plus the recent queue and id counters that change with them. */
    public void saveActivities(Workspace workspace) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (Activity a : workspace.getActivities()) {
            rows.add(List.of(String.valueOf(a.getId()), a.getTitle(), a.getDescription(),
                    String.valueOf(a.getCategoryId()), a.getDate().toString(),
                    String.valueOf(a.getDurationMinutes()), a.getPriority().name(), a.getStatus().name(),
                    String.valueOf(a.getGoalId()), a.getCreatedAt().toString(), String.valueOf(a.isSample())));
        }
        Path dir = openUserDir(workspace.getUser().getUsername());
        writeTable(dir.resolve(ACTIVITIES_FILE), ACTIVITY_HEADER, rows);

        List<List<String>> recentRows = new ArrayList<>();
        for (Activity a : workspace.getRecentActivities().oldestFirst()) {
            recentRows.add(List.of(String.valueOf(a.getId())));
        }
        writeTable(dir.resolve(RECENT_FILE), RECENT_HEADER, recentRows);
        saveMeta(workspace);
    }

    public void saveCategories(Workspace workspace) throws IOException {
        List<List<String>> rows = new ArrayList<>();
        for (Category c : workspace.getCategories()) {
            rows.add(List.of(String.valueOf(c.getId()), c.getName()));
        }
        writeTable(openUserDir(workspace.getUser().getUsername()).resolve(CATEGORIES_FILE), CATEGORY_HEADER, rows);
        saveMeta(workspace);
    }

    /** Saves goals and their milestones (with each milestone's position in the LinkedList). */
    public void saveGoals(Workspace workspace) throws IOException {
        List<List<String>> goalRows = new ArrayList<>();
        List<List<String>> milestoneRows = new ArrayList<>();
        for (Goal g : workspace.getGoals()) {
            goalRows.add(List.of(String.valueOf(g.getId()), g.getTitle(), g.getDescription(),
                    g.getTargetDate().toString(), g.getCreatedAt().toString(), String.valueOf(g.isSample())));
            int position = 0;
            for (Milestone m : g.getMilestones()) {
                milestoneRows.add(List.of(String.valueOf(g.getId()), String.valueOf(position++),
                        String.valueOf(m.getId()), m.getTitle(), String.valueOf(m.isCompleted())));
            }
        }
        Path dir = openUserDir(workspace.getUser().getUsername());
        writeTable(dir.resolve(GOALS_FILE), GOAL_HEADER, goalRows);
        writeTable(dir.resolve(MILESTONES_FILE), MILESTONE_HEADER, milestoneRows);
        saveMeta(workspace);
    }

    public void saveWorkspace(Workspace workspace) throws IOException {
        saveCategories(workspace);
        saveGoals(workspace);
        saveActivities(workspace);
    }

    private void saveMeta(Workspace workspace) throws IOException {
        Properties meta = new Properties();
        meta.setProperty("nextActivityId", String.valueOf(workspace.getNextActivityId()));
        meta.setProperty("nextCategoryId", String.valueOf(workspace.getNextCategoryId()));
        meta.setProperty("nextGoalId", String.valueOf(workspace.getNextGoalId()));
        meta.setProperty("nextMilestoneId", String.valueOf(workspace.getNextMilestoneId()));
        meta.setProperty("sampleDataSeeded", String.valueOf(workspace.isSampleDataSeeded()));
        writeProperties(getUserDir(workspace.getUser().getUsername()).resolve(META_FILE), meta,
                "Momentum workspace counters");
    }

    // ================================================================ app settings

    /** App-wide preferences; returns empty settings if the file is missing or unreadable. */
    public Properties loadSettings() {
        try {
            return readProperties(dataDir.resolve(SETTINGS_FILE), new LoadReport());
        } catch (IOException e) {
            return new Properties();
        }
    }

    public void saveSettings(Properties settings) throws IOException {
        writeProperties(dataDir.resolve(SETTINGS_FILE), settings, "Momentum settings");
    }

    // ================================================================ low-level file access

    /**
     * Reads a CSV table, drops its header row and any row with the wrong number of values.
     * A missing file or an empty file returns no rows.
     */
    private List<List<String>> readTable(Path file, String[] header, LoadReport report) throws IOException {
        return validRows(parseFile(file, report), header, file, report);
    }

    /** Every row of a CSV file, including the header; no rows if it is missing or unreadable. */
    private List<List<String>> parseFile(Path file, LoadReport report) throws IOException {
        if (!Files.exists(file)) {
            return new ArrayList<>();
        }
        String content;
        try {
            content = Files.readString(file, StandardCharsets.UTF_8);
        } catch (CharacterCodingException e) {
            report.addWarning(file.getFileName() + " is not valid UTF-8 text and could not be read.");
            backupDamagedFile(file, report);
            return new ArrayList<>();
        }
        try {
            return CsvUtil.parse(content);
        } catch (CsvFormatException e) {
            report.addWarning(file.getFileName() + " could not be read: " + e.getMessage() + ".");
            backupDamagedFile(file, report);
            return new ArrayList<>();
        }
    }

    /** The rows below the header that have the right number of values. */
    private List<List<String>> validRows(List<List<String>> rows, String[] header, Path file, LoadReport report)
            throws IOException {
        List<List<String>> valid = new ArrayList<>();
        int start = 0;
        if (!rows.isEmpty() && isHeader(rows.get(0), header)) {
            start = 1;
        }
        for (int i = start; i < rows.size(); i++) {
            List<String> row = rows.get(i);
            if (row.size() == header.length) {
                valid.add(row);
            } else {
                report.addWarning(file.getFileName() + " record " + (i - start + 1) + " has " + row.size()
                        + " values instead of " + header.length + " and was skipped.");
                backupDamagedFile(file, report);
            }
        }
        return valid;
    }

    private void writeTable(Path file, String[] header, List<List<String>> rows) throws IOException {
        List<List<String>> all = new ArrayList<>(rows.size() + 1);
        all.add(Arrays.asList(header));
        all.addAll(rows);
        writeAtomically(file, CsvUtil.toCsv(all));
    }

    private Properties readProperties(Path file, LoadReport report) throws IOException {
        Properties properties = new Properties();
        if (Files.exists(file)) {
            try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
                properties.load(reader);
            } catch (IllegalArgumentException | CharacterCodingException e) {
                report.addWarning(file.getFileName() + " could not be read; default values were used.");
                backupDamagedFile(file, report);
            }
        }
        return properties;
    }

    private void writeProperties(Path file, Properties properties, String comment) throws IOException {
        StringWriter text = new StringWriter();
        properties.store(text, comment);
        writeAtomically(file, text.toString());
    }

    /**
     * Safe file replacement: write everything to a temporary file next to the target,
     * then move it over the target in one step.
     */
    public static void writeAtomically(Path target, String content) throws IOException {
        Path directory = target.toAbsolutePath().getParent();
        Files.createDirectories(directory);
        Path temp = Files.createTempFile(directory, target.getFileName().toString() + ".", ".tmp");
        try {
            Files.writeString(temp, content, StandardCharsets.UTF_8);
            moveIntoPlace(temp, target);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void moveIntoPlace(Path temp, Path target) throws IOException {
        // Sync tools (OneDrive) and antivirus scanners can hold a file for a moment on
        // Windows, so a refused move is retried a few times before giving up.
        for (int attempt = 1; ; attempt++) {
            try {
                try {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
                } catch (AtomicMoveNotSupportedException e) {
                    Files.move(temp, target, StandardCopyOption.REPLACE_EXISTING);
                }
                return;
            } catch (AccessDeniedException e) {
                if (attempt == 5) {
                    throw e;
                }
                try {
                    Thread.sleep(40L * attempt);
                } catch (InterruptedException interrupted) {
                    Thread.currentThread().interrupt();
                    throw e;
                }
            }
        }
    }

    // ================================================================ helpers

    private void skipRow(Path file, int record, RuntimeException e, LoadReport report) throws IOException {
        report.addWarning(file.getFileName() + " record " + record + " was skipped (" + describe(e) + ").");
        backupDamagedFile(file, report);
    }

    /** Keeps a copy of a damaged file before the app saves a cleaned version over it. */
    private void backupDamagedFile(Path file, LoadReport report) throws IOException {
        if (!Files.exists(file) || !backedUpThisSession.add(file)) {
            return;
        }
        Path copy = file.resolveSibling(file.getFileName() + ".damaged-" + stamp());
        Files.copy(file, copy, StandardCopyOption.REPLACE_EXISTING);
        report.addWarning("The original " + file.getFileName() + " was kept as " + copy.getFileName() + ".");
    }

    private static String stamp() {
        return LocalDateTime.now().truncatedTo(ChronoUnit.SECONDS).format(BACKUP_STAMP);
    }

    private static String describe(RuntimeException e) {
        if (e instanceof NumberFormatException) {
            return "a number could not be read";
        }
        if (e instanceof DateTimeParseException) {
            return "a date could not be read";
        }
        return e.getMessage() == null ? "invalid value" : e.getMessage();
    }

    private static boolean isHeader(List<String> row, String[] header) {
        return !row.isEmpty() && row.get(0).trim().equalsIgnoreCase(header[0]);
    }

    private static int intProperty(Properties properties, String key) {
        try {
            return Integer.parseInt(properties.getProperty(key, "1").trim());
        } catch (NumberFormatException e) {
            return 1; // the workspace raises counters above every loaded id anyway
        }
    }
}
