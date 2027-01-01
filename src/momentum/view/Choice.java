package momentum.view;

/**
 * An item of a drop-down list: the id of a record (category, goal) and the text shown.
 * Id 0 is used for "All categories", "No goal" and similar entries.
 */
public record Choice(int id, String label) {

    @Override
    public String toString() {
        return label;
    }
}
