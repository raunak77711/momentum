package momentum.util;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Collects problems found while loading data files (damaged rows, unreadable files)
 * so they can be shown to the user once, instead of being silently ignored.
 */
public class LoadReport {

    private final List<String> warnings = new ArrayList<>();

    public void addWarning(String warning) {
        warnings.add(warning);
    }

    public boolean hasWarnings() {
        return !warnings.isEmpty();
    }

    public List<String> getWarnings() {
        return Collections.unmodifiableList(warnings);
    }

    /** A short multi-line summary (at most five lines) for a dialog. */
    public String summary() {
        StringBuilder text = new StringBuilder();
        int shown = Math.min(5, warnings.size());
        for (int i = 0; i < shown; i++) {
            text.append("\u2022 ").append(warnings.get(i)).append('\n');
        }
        if (warnings.size() > shown) {
            text.append("\u2022 and ").append(warnings.size() - shown).append(" more.\n");
        }
        return text.toString().trim();
    }
}
