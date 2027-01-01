package momentum.view;

/**
 * A screen that can redraw itself from the current application data. The navigation
 * controller calls {@link #refresh()} when the screen is shown and whenever the data
 * changes (create, update, delete, undo), so statistics are never out of date.
 */
public interface Refreshable {

    void refresh();
}
