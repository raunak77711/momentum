package momentum.controller;

import java.time.Clock;

import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.UndoAction;
import momentum.model.Workspace;
import momentum.util.FileHandler;

/**
 * Lets an administrator create, edit, delete and undo activity records of one account.
 * Validation, saving, rollback, the recent queue and undo are inherited unchanged from
 * {@link ActivityController}, so an administrator follows the same rules as the owner. Only
 * two things are added: the permission check before and the audit entry after each change.
 */
public class AdminActivityController extends ActivityController {

    private final String owner;
    private final AdminOperations operations;
    private final UndoOrder undoOrder;

    /** Told about every saved change, so the console can undo the latest one of any account. */
    interface UndoOrder {
        void changed(String owner, boolean undone);
    }

    AdminActivityController(Workspace workspace, FileHandler fileHandler, Clock clock, AdminOperations operations,
                            UndoOrder undoOrder) {
        super(workspace, fileHandler, clock);
        this.owner = workspace.getUser().getUsername();
        this.operations = operations;
        this.undoOrder = undoOrder;
    }

    @Override
    protected void beforeChange() {
        operations.requireAdmin();
    }

    @Override
    protected void afterChange(UndoAction action, boolean undone, boolean saved) {
        Action done = undone ? Action.CHANGE_UNDONE : switch (action.getType()) {
            case CREATE -> Action.RECORD_CREATED;
            case UPDATE -> Action.RECORD_UPDATED;
            case DELETE -> Action.RECORD_DELETED;
        };
        operations.log(done, AuditEntry.activity(owner, action.getActivityId()), saved);
        if (saved) {
            undoOrder.changed(owner, undone);
        }
    }

    @Override
    public String getOwnerLabel() {
        return "@" + owner;
    }
}
