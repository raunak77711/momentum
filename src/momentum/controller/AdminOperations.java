package momentum.controller;

import java.io.IOException;

import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.model.User;
import momentum.util.AuthorizationException;

/**
 * The frame around every administrative change: check the permission, do the work, write the
 * audit entry. Keeping it in one place means no operation can forget one of the three.
 */
class AdminOperations {

    /** The work itself; it may fail to save. */
    @FunctionalInterface
    interface Operation {
        void run() throws IOException;
    }

    private final AuthorizationService authorization;
    private final AuditLog auditLog;

    AdminOperations(AuthorizationService authorization, AuditLog auditLog) {
        this.authorization = authorization;
        this.auditLog = auditLog;
    }

    void requireAdmin() {
        authorization.requireAdmin();
    }

    /**
     * Runs one change. A refused rule is logged as Denied and a file error as Failed. Input that
     * is merely invalid (ValidationException) changes nothing and is not logged.
     */
    void run(Action action, String target, Operation operation) throws IOException {
        User admin = authorization.requireAdmin();
        try {
            operation.run();
        } catch (AuthorizationException e) {
            auditLog.record(admin.getUsername(), action, target, Outcome.DENIED);
            throw e;
        } catch (IOException e) {
            auditLog.record(admin.getUsername(), action, target, Outcome.FAILED);
            throw e;
        }
        auditLog.record(admin.getUsername(), action, target, Outcome.SUCCESS);
    }

    /** Logs a change that has already been made (or has failed to save) by a controller. */
    void log(Action action, String target, boolean saved) {
        auditLog.record(authorization.requireAdmin().getUsername(), action, target,
                saved ? Outcome.SUCCESS : Outcome.FAILED);
    }
}
