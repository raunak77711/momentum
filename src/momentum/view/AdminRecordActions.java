package momentum.view;

import java.awt.Component;
import java.util.List;

import momentum.components.Dialogs;
import momentum.components.Toast;
import momentum.components.Toast.Kind;
import momentum.controller.AdminData;
import momentum.model.Activity;
import momentum.model.ActivityRecord;

/**
 * Create, view, edit, delete and undo for records of any account. It finds the controller of
 * the account that owns the record and then uses the same dialogs as the user workspace
 * ({@link ActivityActions}), so both show and check a record in the same way.
 */
class AdminRecordActions {

    private final AdminData data;

    AdminRecordActions(AdminData data) {
        this.data = data;
    }

    private ActivityActions of(String owner) {
        return new ActivityActions(data.activitiesOf(owner));
    }

    /**
     * Opens the form for a new record.
     *
     * @param owner the account it will belong to, or null to ask for it first
     * @return the new record's owner and number, or null when cancelled
     */
    ActivityRecord create(Component parent, String owner) {
        String chosen = owner;
        if (chosen == null) {
            List<String> owners = data.getOwners();
            if (owners.isEmpty()) {
                Dialogs.message(parent, "No accounts yet",
                        "A record needs an owner. Records can be added when a user has registered.", false);
                return null;
            }
            chosen = Dialogs.choose(parent, "New record", "Every record belongs to one account and stays there.",
                    "Account", owners, "Continue");
            if (chosen == null) {
                return null;
            }
        }
        Activity created = of(chosen).create(parent);
        return created == null ? null : new ActivityRecord(chosen, created, "");
    }

    void view(Component parent, ActivityRecord record) {
        if (record != null) {
            of(record.owner()).view(parent, record.activity().getId());
        }
    }

    void edit(Component parent, ActivityRecord record) {
        if (record != null) {
            of(record.owner()).edit(parent, record.activity().getId());
        }
    }

    void delete(Component parent, ActivityRecord record) {
        if (record != null) {
            of(record.owner()).delete(parent, record.activity().getId());
        }
    }

    /** Reverses the administrator's latest record change, whichever account it was in. */
    void undo(Component parent) {
        String owner = data.ownerOfLastChange();
        if (owner == null) {
            Toast.show(parent, "Nothing to undo", Kind.INFO);
        } else {
            of(owner).undo(parent);
        }
    }

    boolean canUndo() {
        return data.ownerOfLastChange() != null;
    }

    /** Text for the Undo button's tooltip. */
    String describeUndo() {
        String owner = data.ownerOfLastChange();
        return owner == null ? "Nothing to undo"
                : data.activitiesOf(owner).describeNextUndo() + " (@" + owner + ", Ctrl+Z)";
    }
}
