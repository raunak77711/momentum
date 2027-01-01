package momentum.model;

/**
 * One reversible change to the activity list, pushed onto the undo {@link java.util.Stack}.
 * <p>
 * The stack is last-in-first-out, so the most recent change is always undone first.
 * Each action stores exactly what is needed to reverse it:
 * <ul>
 *   <li>CREATE - a copy of the new activity; undo removes it again.</li>
 *   <li>UPDATE - a copy of the activity <em>before</em> the edit; undo copies those values back.</li>
 *   <li>DELETE - a copy of the deleted activity and its index; undo re-inserts it at that position.</li>
 * </ul>
 * The category name is remembered too, so a record can still be restored if its category
 * was deleted after the change was made.
 */
public final class UndoAction {

    /** The kind of change that was made. */
    public enum Type {
        CREATE("creation"),
        UPDATE("edit"),
        DELETE("deletion");

        private final String noun;

        Type(String noun) {
            this.noun = noun;
        }

        public String getNoun() {
            return noun;
        }
    }

    private final Type type;
    private final Activity snapshot;
    private final int index;
    private final String categoryName;

    private UndoAction(Type type, Activity snapshot, int index, String categoryName) {
        this.type = type;
        this.snapshot = snapshot.copy();
        this.index = index;
        this.categoryName = categoryName;
    }

    public static UndoAction forCreate(Activity created, String categoryName) {
        return new UndoAction(Type.CREATE, created, -1, categoryName);
    }

    public static UndoAction forUpdate(Activity before, String categoryName) {
        return new UndoAction(Type.UPDATE, before, -1, categoryName);
    }

    public static UndoAction forDelete(Activity deleted, int index, String categoryName) {
        return new UndoAction(Type.DELETE, deleted, index, categoryName);
    }

    public Type getType() {
        return type;
    }

    /** Returns a fresh copy so callers can never change the stored snapshot by accident. */
    public Activity getSnapshot() {
        return snapshot.copy();
    }

    public int getActivityId() {
        return snapshot.getId();
    }

    /** Position the deleted activity had in the list (only meaningful for DELETE). */
    public int getIndex() {
        return index;
    }

    public String getCategoryName() {
        return categoryName;
    }

    /** Human-readable summary, e.g. Undo deletion of "Morning run". */
    public String describe() {
        return "Undo " + type.getNoun() + " of \u201C" + snapshot.getTitle() + "\u201D";
    }
}
