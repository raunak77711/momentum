package momentum.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;

/** Lets administrators read, search and filter the audit log. Entries cannot be changed. */
public class AuditController {

    private final AuthorizationService authorization;
    private final AuditLog auditLog;

    public AuditController(AuthController auth) {
        this.authorization = auth.getAuthorization();
        this.auditLog = auth.getAuditLog();
    }

    public int countEntries() throws IOException {
        authorization.requireAdmin();
        return auditLog.getEntries().size();
    }

    /**
     * Entries whose administrator, action, target or date contains the text (linear search),
     * newest first.
     *
     * @param action  only this action, or null for all
     * @param outcome only this outcome, or null for all
     */
    public List<AuditEntry> find(String text, Action action, Outcome outcome) throws IOException {
        authorization.requireAdmin();
        String needle = text == null ? "" : text.trim().toLowerCase(Locale.ROOT);
        List<AuditEntry> entries = auditLog.getEntries();
        List<AuditEntry> matches = new ArrayList<>();
        for (int i = entries.size() - 1; i >= 0; i--) { // stored oldest first, so walk backwards
            AuditEntry entry = entries.get(i);
            String searched = entry.administrator() + " " + entry.action() + " " + entry.target() + " "
                    + entry.timestamp().toLocalDate();
            if ((action == null || entry.action() == action) && (outcome == null || entry.outcome() == outcome)
                    && searched.toLowerCase(Locale.ROOT).contains(needle)) {
                matches.add(entry);
            }
        }
        return matches;
    }

    /** Why the log is incomplete or not saved yet, or null when all is well. */
    public String getProblem() {
        return auditLog.getProblem();
    }
}
