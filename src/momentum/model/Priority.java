package momentum.model;

/**
 * How important an activity is. The declaration order (LOW, MEDIUM, HIGH) is the
 * natural sort order used by merge sort when sorting "by priority".
 */
public enum Priority {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High");

    private final String label;

    Priority(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }

    /**
     * Converts stored or typed text ("HIGH", "High", " high ") back into a Priority.
     *
     * @throws IllegalArgumentException if the text is not a known priority
     */
    public static Priority fromText(String text) {
        if (text != null) {
            String value = text.trim();
            for (Priority priority : values()) {
                if (priority.name().equalsIgnoreCase(value) || priority.label.equalsIgnoreCase(value)) {
                    return priority;
                }
            }
        }
        throw new IllegalArgumentException("Unknown priority: " + text);
    }

    @Override
    public String toString() {
        return label;
    }
}
