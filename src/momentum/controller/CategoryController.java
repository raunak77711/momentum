package momentum.controller;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;

import momentum.model.Activity;
import momentum.model.Category;
import momentum.model.CategoryStat;
import momentum.model.Workspace;
import momentum.util.AuthorizationException;
import momentum.util.FileHandler;
import momentum.util.SortUtil;
import momentum.util.ValidationException;
import momentum.util.Validator;

/**
 * Creates, renames and deletes categories. Duplicate names are rejected through the
 * Workspace's HashSet of normalised names ("  Fitness " and "fitness" are the same name).
 * <p>
 * {@link #beforeChange()} and {@link #afterChange} are empty here; AdminCategoryController
 * overrides them to check permissions and write the audit log.
 */
public class CategoryController {

    /** The kinds of change, passed to {@link #afterChange}. */
    protected enum Change {
        CREATE, RENAME, DELETE
    }

    private final Workspace workspace;
    private final FileHandler fileHandler;

    public CategoryController(Workspace workspace, FileHandler fileHandler) {
        this.workspace = workspace;
        this.fileHandler = fileHandler;
    }

    /** Called before anything is changed; may throw AuthorizationException to refuse the change. */
    protected void beforeChange() {
        // the owner may always change their own categories
    }

    /** Called after a change was saved, or after it was reversed because saving failed. */
    protected void afterChange(Change change, int categoryId, boolean saved) {
        // nothing to do for the owner's own categories
    }

    public List<Category> getCategories() {
        return workspace.getCategories();
    }

    /** Every category with its number of activities and completed minutes, A to Z. */
    public List<CategoryStat> getCategoryUsage() {
        List<CategoryStat> usage = new ArrayList<>();
        for (Category category : workspace.getCategories()) {
            int count = 0;
            int minutes = 0;
            for (Activity activity : workspace.getActivities()) {
                if (activity.getCategoryId() == category.getId()) {
                    count++;
                    if (activity.isCompleted()) {
                        minutes += activity.getDurationMinutes();
                    }
                }
            }
            usage.add(new CategoryStat(category.getId(), category.getName(), count, minutes));
        }
        return SortUtil.mergeSort(usage, (a, b) -> String.CASE_INSENSITIVE_ORDER.compare(a.name(), b.name()));
    }

    /** Number of activities that use this category (linear traversal). */
    public int countActivities(int categoryId) {
        int count = 0;
        for (Activity activity : workspace.getActivities()) {
            if (activity.getCategoryId() == categoryId) {
                count++;
            }
        }
        return count;
    }

    public Category addCategory(String name) throws IOException {
        beforeChange();
        String clean = Validator.validateCategoryName(name);
        if (workspace.isCategoryNameTaken(clean)) {
            throw new ValidationException(Validator.FIELD_NAME, "A category with this name already exists.");
        }
        Category category = new Category(workspace.takeNextCategoryId(), clean);
        workspace.addCategory(category);
        save(Change.CREATE, category.getId(), () -> workspace.removeCategory(category));
        return category;
    }

    public void renameCategory(int id, String newName) throws IOException {
        beforeChange();
        Category category = requireCategory(id);
        String clean = Validator.validateCategoryName(newName);
        boolean onlyCaseOrSpacing = Category.normalize(clean).equals(Category.normalize(category.getName()));
        if (!onlyCaseOrSpacing && workspace.isCategoryNameTaken(clean)) {
            throw new ValidationException(Validator.FIELD_NAME, "A category with this name already exists.");
        }
        if (clean.equals(category.getName())) {
            return;
        }
        String oldName = category.getName();
        workspace.renameCategory(category, clean);
        save(Change.RENAME, id, () -> workspace.renameCategory(category, oldName));
    }

    /**
     * Deletes an unused category. A category that activities still use cannot be deleted,
     * so no activity is ever left pointing at nothing.
     */
    public void deleteCategory(int id) throws IOException {
        beforeChange();
        Category category = requireCategory(id);
        int used = countActivities(id);
        if (used > 0) {
            throw new ValidationException(Validator.FIELD_NAME, "\u201C" + category.getName() + "\u201D is used by "
                    + used + (used == 1 ? " activity" : " activities")
                    + ". Move those activities to another category first, or choose \u201CMove and delete\u201D.");
        }
        workspace.removeCategory(category);
        save(Change.DELETE, id, () -> workspace.addCategory(category));
    }

    /**
     * Safely deletes a category that is in use: its activities are moved to another
     * category first, then the category is removed.
     *
     * @return how many activities were moved
     */
    public int moveActivitiesAndDelete(int id, int targetCategoryId) throws IOException {
        beforeChange();
        Category category = requireCategory(id);
        Category target = requireCategory(targetCategoryId);
        if (category.getId() == target.getId()) {
            throw new ValidationException(Validator.FIELD_CATEGORY, "Choose a different category to move the activities to.");
        }
        List<Activity> moved = new ArrayList<>();
        for (Activity activity : workspace.getActivities()) {
            if (activity.getCategoryId() == id) {
                activity.setCategoryId(target.getId());
                moved.add(activity);
            }
        }
        workspace.removeCategory(category);
        try {
            fileHandler.saveActivities(workspace);
            fileHandler.saveCategories(workspace);
        } catch (IOException | AuthorizationException e) {
            workspace.addCategory(category);
            for (Activity activity : moved) {
                activity.setCategoryId(id);
            }
            afterChange(Change.DELETE, id, false);
            throw e;
        }
        afterChange(Change.DELETE, id, true);
        workspace.fireDataChanged();
        return moved.size();
    }

    private Category requireCategory(int id) {
        Category category = workspace.findCategory(id);
        if (category == null) {
            throw new IllegalArgumentException("This category no longer exists.");
        }
        return category;
    }

    /** Saves categories; if that fails, runs the rollback so memory matches the file again. */
    private void save(Change change, int categoryId, Runnable rollback) throws IOException {
        try {
            fileHandler.saveCategories(workspace);
        } catch (IOException | AuthorizationException e) {
            rollback.run();
            afterChange(change, categoryId, false);
            throw e;
        }
        afterChange(change, categoryId, true);
        workspace.fireDataChanged();
    }
}
