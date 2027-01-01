package momentum.model;

/**
 * One step towards a goal. Milestones have no position field: their order is
 * simply their position inside the goal's LinkedList.
 */
public class Milestone {

    private final int id;
    private String title;
    private boolean completed;

    public Milestone(int id, String title, boolean completed) {
        this.id = id;
        this.title = title;
        this.completed = completed;
    }

    public int getId() {
        return id;
    }

    public String getTitle() {
        return title;
    }

    public void setTitle(String title) {
        this.title = title;
    }

    public boolean isCompleted() {
        return completed;
    }

    public void setCompleted(boolean completed) {
        this.completed = completed;
    }

    @Override
    public String toString() {
        return title;
    }
}
