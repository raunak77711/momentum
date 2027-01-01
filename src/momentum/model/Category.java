package momentum.model;

import java.util.Locale;
import java.util.Objects;

/**
 * A user-defined activity category such as "Academics" or "Fitness".
 * Activities store the category id (not the name), so renaming a category
 * never breaks the link between an activity and its category.
 */
public class Category {

    private final int id;
    private String name;

    public Category(int id, String name) {
        this.id = id;
        this.name = name;
    }

    /**
     * Normalised form of a category name, used as the key in the duplicate-check HashSet:
     * surrounding spaces removed, inner runs of spaces collapsed to one, lower case.
     * "  Creative   Work " and "creative work" therefore count as the same name.
     */
    public static String normalize(String name) {
        if (name == null) {
            return "";
        }
        return name.trim().replaceAll("\\s+", " ").toLowerCase(Locale.ROOT);
    }

    public int getId() {
        return id;
    }

    public String getName() {
        return name;
    }

    public void setName(String name) {
        this.name = name;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof Category)) {
            return false;
        }
        return id == ((Category) other).id;
    }

    @Override
    public int hashCode() {
        return Objects.hash(id);
    }

    /** Shown directly by combo boxes and lists. */
    @Override
    public String toString() {
        return name;
    }
}
