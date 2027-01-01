package momentum.view;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.Dialog;
import java.awt.event.KeyEvent;
import java.io.IOException;
import java.time.LocalDate;

import javax.swing.AbstractAction;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.SwingUtilities;

import momentum.components.Dialogs;
import momentum.components.Toast;
import momentum.components.Toast.Kind;
import momentum.controller.ActivityController;
import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.UndoAction;

/**
 * The activity operations every screen offers (create, view, edit, delete, undo), in one
 * place so Home, Dashboard and Activities behave identically. Each method shows the right
 * dialog, calls the {@link ActivityController} and reports the outcome in a toast. The
 * controller fires a data-change event afterwards, which refreshes all statistics.
 */
public class ActivityActions {

    private final ActivityController controller;

    public ActivityActions(ActivityController controller) {
        this.controller = controller;
    }

    public ActivityController getController() {
        return controller;
    }

    /** Opens the "New activity" form; {@code categoryId} 0 picks the last used category. */
    public Activity create(Component parent, LocalDate date, int categoryId) {
        int preset = categoryId != 0 ? categoryId : lastUsedCategory();
        Activity created = ActivityFormDialog.showCreate(parent, controller, date, preset);
        if (created != null) {
            Toast.show(parent, "Activity \u201C" + created.getTitle() + "\u201D added", Kind.SUCCESS, "Undo",
                    () -> undo(parent));
        }
        return created;
    }

    public Activity create(Component parent) {
        return create(parent, null, 0);
    }

    public void edit(Component parent, int id) {
        Activity activity = controller.findActivity(id);
        if (activity == null) {
            missing(parent);
            return;
        }
        int depthBefore = controller.getUndoDepth();
        Activity updated = ActivityFormDialog.showEdit(parent, controller, activity);
        if (updated != null) {
            boolean changed = controller.getUndoDepth() > depthBefore;
            if (changed) {
                Toast.show(parent, "Changes saved", Kind.SUCCESS, "Undo", () -> undo(parent));
            } else {
                Toast.show(parent, "No changes to save", Kind.INFO);
            }
        }
    }

    /** Asks for confirmation, then deletes. Returns true if the record was deleted. */
    public boolean delete(Component parent, int id) {
        Activity activity = controller.findActivity(id);
        if (activity == null) {
            missing(parent);
            return false;
        }
        boolean confirmed = Dialogs.confirm(parent, "Delete activity?",
                "\u201C" + activity.getTitle() + "\u201D will be removed from "
                        + (controller.getOwnerLabel() == null ? "your" : controller.getOwnerLabel() + "\u2019s")
                        + " records. "
                        + "You can bring it back with Undo (Ctrl+Z).", "Delete", true);
        if (!confirmed) {
            return false;
        }
        try {
            Activity removed = controller.deleteActivity(id);
            Toast.show(parent, "\u201C" + removed.getTitle() + "\u201D deleted", Kind.SUCCESS, "Undo",
                    () -> undo(parent));
            return true;
        } catch (IllegalArgumentException e) {
            Dialogs.message(parent, "Could not delete", e.getMessage(), true);
        } catch (IOException e) {
            saveFailed(parent, e);
        }
        return false;
    }

    /** Quick status change (e.g. ticking an activity off on the Home screen). */
    public void changeStatus(Component parent, int id, ActivityStatus status) {
        try {
            Activity updated = controller.changeStatus(id, status);
            Toast.show(parent, "\u201C" + updated.getTitle() + "\u201D marked " + status.getLabel().toLowerCase(),
                    Kind.SUCCESS, "Undo", () -> undo(parent));
        } catch (IllegalArgumentException e) {
            Dialogs.message(parent, "Status not changed", e.getMessage(), true);
        } catch (IOException e) {
            saveFailed(parent, e);
        }
    }

    /** Reverses the latest create, edit or delete (pops the undo Stack). */
    public void undo(Component parent) {
        try {
            UndoAction undone = controller.undo();
            if (undone == null) {
                Toast.show(parent, "Nothing to undo", Kind.INFO);
                return;
            }
            String title = "\u201C" + undone.getSnapshot().getTitle() + "\u201D";
            String message = switch (undone.getType()) {
                case CREATE -> "Removed " + title + " again";
                case UPDATE -> "Restored the previous version of " + title;
                case DELETE -> "Restored " + title;
            };
            int left = controller.getUndoDepth();
            Toast.show(parent, message + (left > 0 ? "  \u00B7  " + left + " more to undo" : ""), Kind.SUCCESS);
        } catch (IOException e) {
            saveFailed(parent, e);
        }
    }

    /** "Read" view of a record in a small dialog, with Edit and Delete buttons. */
    public void view(Component parent, int id) {
        Activity activity = controller.findActivity(id);
        if (activity == null) {
            missing(parent);
            return;
        }
        JDialog dialog = new JDialog(SwingUtilities.getWindowAncestor(parent), "Activity details",
                Dialog.ModalityType.APPLICATION_MODAL);
        dialog.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);
        ActivityDetailsPanel details = new ActivityDetailsPanel(controller, this);
        details.setActivity(activity);
        details.setBeforeAction(dialog::dispose);
        JPanel content = new JPanel(new BorderLayout());
        content.setBorder(BorderFactory.createEmptyBorder(24, 26, 22, 26));
        content.add(details, BorderLayout.CENTER);
        dialog.setContentPane(content);
        JComponent root = dialog.getRootPane();
        root.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0), "close");
        root.getActionMap().put("close", new AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                dialog.dispose();
            }
        });
        // refresh the dialog if the record changes while it is open (e.g. "Mark completed")
        momentum.model.DataChangeListener listener = () -> {
            Activity current = controller.findActivity(id);
            if (current == null) {
                dialog.dispose();
            } else {
                details.setActivity(current);
            }
        };
        controller.addChangeListener(listener);
        dialog.addWindowListener(new java.awt.event.WindowAdapter() {
            @Override
            public void windowClosed(java.awt.event.WindowEvent e) {
                controller.removeChangeListener(listener);
            }
        });
        dialog.pack();
        dialog.setSize(Math.max(440, dialog.getWidth()), dialog.getHeight());
        dialog.setLocationRelativeTo(dialog.getOwner());
        dialog.setVisible(true);
    }

    private int lastUsedCategory() {
        java.util.List<Activity> recent = controller.getRecentActivities();
        return recent.isEmpty() ? 0 : recent.get(0).getCategoryId();
    }

    private static void missing(Component parent) {
        Dialogs.message(parent, "Activity not found", "This activity no longer exists. It may have been deleted.", true);
    }

    private static void saveFailed(Component parent, IOException e) {
        Dialogs.message(parent, "Could not save",
                "Momentum could not write to its data folder, so the change was not applied.\n\nReason: "
                        + e.getMessage(), true);
    }
}
