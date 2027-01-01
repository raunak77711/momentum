package momentum.controller;

import java.io.IOException;
import java.time.Clock;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.AuditEntry.Outcome;
import momentum.util.FileHandler;
import momentum.util.LoadReport;

/**
 * Keeps the list of administrative operations (an ArrayList, oldest first) and saves it to
 * audit-log.csv after every entry. There is no method that changes or removes an entry.
 * <p>
 * If the file cannot be written the operation itself is not reversed: the entry stays in
 * memory and is saved together with the next one, and the Audit Logs page says so.
 */
class AuditLog {

    private final FileHandler fileHandler;
    private final Clock clock;
    private final ArrayList<AuditEntry> entries = new ArrayList<>();
    private boolean loaded;
    private String saveProblem;
    private String loadWarning;

    AuditLog(FileHandler fileHandler, Clock clock) {
        this.fileHandler = fileHandler;
        this.clock = clock;
    }

    /** Synchronized because sign-in is logged from the background thread that checks the password. */
    synchronized void record(String administrator, Action action, String target, Outcome outcome) {
        try {
            loadIfNeeded();
        } catch (IOException e) {
            // never save over a log that could not be read; keep the entry until it can be
            saveProblem = "The audit log could not be read: " + e.getMessage();
            entries.add(entry(administrator, action, target, outcome));
            return;
        }
        entries.add(entry(administrator, action, target, outcome));
        try {
            fileHandler.saveAuditLog(entries);
            saveProblem = null;
        } catch (IOException e) {
            saveProblem = "The latest entries could not be saved: " + e.getMessage();
        }
    }

    private AuditEntry entry(String administrator, Action action, String target, Outcome outcome) {
        return new AuditEntry(LocalDateTime.now(clock).truncatedTo(ChronoUnit.SECONDS), administrator, action,
                target, outcome);
    }

    /** All entries, oldest first (a copy). */
    synchronized List<AuditEntry> getEntries() throws IOException {
        loadIfNeeded();
        return Collections.unmodifiableList(new ArrayList<>(entries));
    }

    /** Why the log is incomplete or not saved yet, or null when all is well. */
    synchronized String getProblem() {
        return saveProblem != null ? saveProblem : loadWarning;
    }

    private void loadIfNeeded() throws IOException {
        if (!loaded) {
            LoadReport report = new LoadReport();
            List<AuditEntry> stored = fileHandler.loadAuditLog(report);
            entries.addAll(0, stored); // before any entry that is still waiting to be saved
            loaded = true;
            if (report.hasWarnings()) {
                loadWarning = "Part of the audit log was damaged. " + report.getWarnings().get(0);
            }
        }
    }
}
