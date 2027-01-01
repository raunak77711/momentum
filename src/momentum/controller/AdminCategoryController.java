package momentum.controller;

import momentum.model.AuditEntry;
import momentum.model.AuditEntry.Action;
import momentum.model.Workspace;
import momentum.util.FileHandler;

/**
 * Lets an administrator manage the categories of one account. The duplicate check and the
 * "move activities first" rule are inherited from {@link CategoryController}; the permission
 * check and the audit entry are added.
 */
public class AdminCategoryController extends CategoryController {

    private final String owner;
    private final AdminOperations operations;

    AdminCategoryController(Workspace workspace, FileHandler fileHandler, AdminOperations operations) {
        super(workspace, fileHandler);
        this.owner = workspace.getUser().getUsername();
        this.operations = operations;
    }

    @Override
    protected void beforeChange() {
        operations.requireAdmin();
    }

    @Override
    protected void afterChange(Change change, int categoryId, boolean saved) {
        Action done = switch (change) {
            case CREATE -> Action.CATEGORY_CREATED;
            case RENAME -> Action.CATEGORY_RENAMED;
            case DELETE -> Action.CATEGORY_DELETED;
        };
        operations.log(done, AuditEntry.category(owner, categoryId), saved);
    }
}
