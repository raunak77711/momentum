package momentum.model;

/**
 * Progress state of an activity. "Pending" in the dashboard means any status
 * that is not COMPLETED (Planned or In Progress).
 */
public enum ActivityStatus {
    PLANNED("Planned"),
    IN_PROGRESS("In Progress"),
    COMPLETED("Completed");

    private final String label;

    ActivityStatus(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /** True for Planned and In Progress activities. */
    public boolean isPending() {
        return this != COMPLETED;
    }

    /**
     * Converts stored or typed text ("IN_PROGRESS", "In Progress") into a status.
     *
     * @throws IllegalArgumentException if the text is not a known status
     */
    public static ActivityStatus fromText(String text) {
        if (text != null) {
            String value = text.trim();
            for (ActivityStatus status : values()) {
                if (status.name().equalsIgnoreCase(value) || status.label.equalsIgnoreCase(value)) {
                    return status;
                }
            }
        }
        throw new IllegalArgumentException("Unknown status: " + text);
    }

    @Override
    public String toString() {
        return label;
    }
}
