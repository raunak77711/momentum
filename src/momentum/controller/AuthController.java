package momentum.controller;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.Locale;

import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.Role;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.FileHandler;
import momentum.util.LoadReport;
import momentum.util.PasswordUtil;
import momentum.util.SampleData;
import momentum.util.ValidationException;
import momentum.util.Validator;

/**
 * Local registration, the two sign-ins (user and administrator), the one-time administrator
 * set-up and loading of the signed-in user's workspace.
 * Passwords are hashed with a random salt (PasswordUtil); they are never stored.
 * <p>
 * This is the only class that starts a {@link Session}, and it only does so after checking a
 * password or creating an account.
 */
public class AuthController {

    /** Salt used when the username is unknown, so that takes as long as a wrong password. */
    private static final String UNKNOWN_USER_SALT = PasswordUtil.generateSalt();
    /** Letters and digits of the set-up code, without look-alikes such as 0/O and 1/I/L. */
    private static final String CODE_CHARACTERS = "ABCDEFGHJKMNPQRSTUVWXYZ23456789";
    private static final int CODE_LENGTH = 12;

    private final FileHandler fileHandler;
    private final Clock clock;
    private final int iterations;
    private final AccountRegistry accounts;
    private final Session session = new Session();
    private final AuditLog auditLog;
    private final AuthorizationService authorization;
    private String setupCode;
    private LoadReport lastLoadReport = new LoadReport();

    public AuthController(FileHandler fileHandler, Clock clock) {
        this(fileHandler, clock, PasswordUtil.DEFAULT_ITERATIONS);
    }

    /** Lets tests and tools use fewer hashing iterations so they run quickly. */
    public AuthController(FileHandler fileHandler, Clock clock, int iterations) {
        this.fileHandler = fileHandler;
        this.clock = clock;
        this.iterations = iterations;
        this.accounts = new AccountRegistry(fileHandler);
        this.auditLog = new AuditLog(fileHandler, clock);
        this.authorization = new AuthorizationService(session, accounts, auditLog);
    }

    // ================================================================ registration

    /**
     * Creates an ordinary account and signs it in. There is no parameter for the role:
     * registration always makes a {@link Role#USER}. Fields are checked in the order they
     * appear on the form, and the first problem is reported with the name of its field.
     */
    public User register(String displayName, String username, char[] password, char[] confirmation)
            throws IOException {
        User user = accounts.addUser(newAccount(displayName, username, password, confirmation, Role.USER));
        session.begin(user);
        return user;
    }

    private User newAccount(String displayName, String username, char[] password, char[] confirmation, Role role)
            throws IOException {
        String cleanName = Validator.validateDisplayName(displayName);
        String cleanUsername = Validator.validateUsername(username);
        if (accounts.isUsernameTaken(cleanUsername)) {
            throw new ValidationException(Validator.FIELD_USERNAME,
                    "The username \u201C" + cleanUsername + "\u201D is already taken. Choose a different one.");
        }
        Validator.validatePassword(password, confirmation);

        String salt = PasswordUtil.generateSalt();
        String hash = PasswordUtil.hash(password, salt, iterations);
        return new User(0, cleanUsername, cleanName, salt, hash, iterations,
                LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS), role, true);
    }

    // ================================================================ signing in and out

    /** Signs in an ordinary user when the username and password match; otherwise throws. */
    public User login(String username, char[] password) throws IOException {
        requireCredentials(username, password, "Enter your username.");
        User user = checkPassword(username, password, "Incorrect username or password.");
        if (user.isAdmin()) {
            throw new ValidationException(Validator.FIELD_PASSWORD,
                    "This is an administrator account. Use Admin Login to sign in.");
        }
        session.begin(user);
        return user;
    }

    /**
     * Signs in an administrator. A correct password is not enough: the account must also have
     * the role ADMIN. Every attempt is written to the audit log.
     */
    public User loginAdmin(String username, char[] password) throws IOException {
        requireCredentials(username, password, "Enter the administrator username.");
        try {
            User user = checkPassword(username, password, "Incorrect administrator username or password.");
            if (!user.isAdmin()) {
                throw new ValidationException(Validator.FIELD_PASSWORD,
                        "This account does not have administrator access. Go back to the user login.");
            }
            session.begin(user);
            auditLog.record(user.getUsername(), Action.SIGN_IN, AuditEntry.account(user.getUsername()),
                    Outcome.SUCCESS);
            return user;
        } catch (ValidationException e) {
            User typed = accounts.find(cleanUsername(username));
            // text that matches no account is not logged: it could be a password typed in the wrong field
            String name = typed == null ? "unknown" : typed.getUsername();
            auditLog.record(name, Action.SIGN_IN, AuditEntry.account(name), Outcome.DENIED);
            throw e;
        }
    }

    private static void requireCredentials(String username, char[] password, String usernameMessage) {
        if (username == null || username.isBlank()) {
            throw new ValidationException(Validator.FIELD_USERNAME, usernameMessage);
        }
        if (password == null || password.length == 0) {
            throw new ValidationException(Validator.FIELD_PASSWORD, "Enter your password.");
        }
    }

    /**
     * Returns the active account with this username and password. An unknown username and a wrong
     * password give the same message after the same amount of hashing, so accounts cannot be
     * probed; that an account is deactivated is only told to someone who knows its password.
     */
    private User checkPassword(String username, char[] password, String wrongMessage) throws IOException {
        User user = accounts.find(cleanUsername(username));
        if (user == null) {
            PasswordUtil.hash(password, UNKNOWN_USER_SALT, iterations);
            throw new ValidationException(Validator.FIELD_PASSWORD, wrongMessage);
        }
        if (!PasswordUtil.verify(password, user.getSalt(), user.getPasswordHash(), user.getIterations())) {
            throw new ValidationException(Validator.FIELD_PASSWORD, wrongMessage);
        }
        if (!user.isActive()) {
            throw new ValidationException(Validator.FIELD_PASSWORD,
                    "This account has been deactivated. Ask the administrator of this computer to activate it.");
        }
        return user;
    }

    private static String cleanUsername(String username) {
        return username.trim().toLowerCase(Locale.ROOT);
    }

    /** Ends the session: from now on neither records nor administrator operations are available. */
    public void logout() {
        User user = session.getUser();
        if (user != null && user.isAdmin()) {
            auditLog.record(user.getUsername(), Action.SIGN_OUT, AuditEntry.account(user.getUsername()),
                    Outcome.SUCCESS);
        }
        session.end();
    }

    // ================================================================ first administrator

    /** True while this computer has no active administrator, so one has to be set up first. */
    public boolean isAdminSetupRequired() throws IOException {
        return !accounts.hasActiveAdministrator();
    }

    /**
     * Starts the administrator set-up: writes a new random code to a file in the data folder.
     * Typing that code proves that the person can open files on this computer, which somebody
     * who only sees the Momentum window cannot do.
     *
     * @return the file that contains the code
     */
    public Path beginAdminSetup() throws IOException {
        requireSetupAllowed();
        SecureRandom random = new SecureRandom();
        StringBuilder code = new StringBuilder();
        for (int i = 0; i < CODE_LENGTH; i++) {
            if (i > 0 && i % 4 == 0) {
                code.append('-');
            }
            code.append(CODE_CHARACTERS.charAt(random.nextInt(CODE_CHARACTERS.length())));
        }
        fileHandler.saveSetupCode(code.toString());
        setupCode = code.toString();
        return fileHandler.getSetupCodeFile();
    }

    /** Creates the first administrator and signs in. The code is used up and its file is deleted. */
    public User setUpAdministrator(String code, String displayName, String username, char[] password,
                                   char[] confirmation) throws IOException {
        requireSetupAllowed();
        if (setupCode == null || !MessageDigest.isEqual(codeBytes(setupCode), codeBytes(code))) {
            throw new ValidationException(Validator.FIELD_SETUP_CODE, "This is not the code in "
                    + fileHandler.getSetupCodeFile().getFileName() + ". Open the file again and copy the code.");
        }
        User admin = accounts.addAdministrator(newAccount(displayName, username, password, confirmation, Role.ADMIN));
        cancelAdminSetup();
        session.begin(admin);
        auditLog.record(admin.getUsername(), Action.ADMIN_SET_UP, AuditEntry.account(admin.getUsername()),
                Outcome.SUCCESS);
        return admin;
    }

    /** Makes the current set-up code useless and deletes its file. */
    public void cancelAdminSetup() {
        setupCode = null;
        try {
            fileHandler.deleteSetupCode();
        } catch (IOException e) {
            // harmless: the code in the file is no longer accepted
            System.err.println("The used setup code file was not deleted: " + e.getMessage());
        }
    }

    private void requireSetupAllowed() throws IOException {
        if (accounts.isDamaged()) {
            // the damaged part may contain the administrator, so nobody may take that place
            throw new AuthorizationException("Part of the accounts file could not be read, so an administrator "
                    + "cannot be set up now. Restore users.csv from a backup and start Momentum again.");
        }
        if (!isAdminSetupRequired()) {
            throw new AuthorizationException("This computer already has an administrator.");
        }
    }

    /** Capital letters, spaces and dashes do not matter when the code is typed. */
    private static byte[] codeBytes(String code) {
        String clean = code == null ? "" : code.replaceAll("[\\s-]", "").toUpperCase(Locale.ROOT);
        return clean.getBytes(StandardCharsets.UTF_8);
    }

    // ================================================================ workspace

    /**
     * Loads the user's records. A new account gets the suggested categories and the
     * demonstration records once; they are never added again on later starts.
     */
    public Workspace openWorkspace(User user) throws IOException {
        Workspace workspace = new Workspace(user);
        LoadReport report = new LoadReport();
        fileHandler.loadWorkspace(workspace, report);
        lastLoadReport = report;

        if (!workspace.isSampleDataSeeded()) {
            boolean brandNew = workspace.getActivityCount() == 0 && workspace.getGoals().isEmpty();
            if (workspace.getCategories().isEmpty()) {
                SampleData.addDefaultCategories(workspace);
            }
            if (brandNew) {
                SampleData.addSampleRecords(workspace, LocalDate.now(clock), LocalDateTime.now(clock));
            }
            workspace.setSampleDataSeeded(true);
            fileHandler.saveWorkspace(workspace);
        }
        return workspace;
    }

    /** Problems found while loading the last workspace (damaged rows etc.). */
    public LoadReport getLastLoadReport() {
        return lastLoadReport;
    }

    /** Reads the accounts (and upgrades an old accounts file); returns the problems found. */
    public LoadReport checkUsersFile() throws IOException {
        return accounts.load();
    }

    // ================================================================ shared with the Admin Console

    /** The rules about who may do what; FileHandler asks it too, as its access policy. */
    public AuthorizationService getAuthorization() {
        return authorization;
    }

    AccountRegistry getAccounts() {
        return accounts;
    }

    AuditLog getAuditLog() {
        return auditLog;
    }
}
