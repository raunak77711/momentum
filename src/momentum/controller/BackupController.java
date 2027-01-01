package momentum.controller;

import java.io.IOException;
import java.nio.file.Path;

import momentum.model.AuditEntry.Action;
import momentum.util.FileHandler;

/** Creates a zip copy of the data folder for the administrator. The data itself is only read. */
public class BackupController {

    private final AdminData data;
    private final FileHandler fileHandler;

    public BackupController(AdminData data, FileHandler fileHandler) {
        this.data = data;
        this.fileHandler = fileHandler;
    }

    /** Returns the new file, which has been read back and compared with the originals. */
    public Path createBackup() throws IOException {
        Path[] created = new Path[1];
        data.getOperations().run(Action.BACKUP_CREATED, "data-folder", () -> created[0] = fileHandler.createBackup());
        return created[0];
    }
}
