package momentum.model;

/**
 * Observer used by the views: the Workspace calls {@link #onDataChanged()} after every
 * saved change, so the home screen, dashboard and tables refresh straight away.
 */
@FunctionalInterface
public interface DataChangeListener {
    void onDataChanged();
}
