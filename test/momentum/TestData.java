package momentum;

import java.time.LocalDate;
import java.time.LocalDateTime;

import momentum.model.Activity;
import momentum.model.ActivityStatus;
import momentum.model.Priority;
import momentum.model.User;

/** Small factory methods that keep the tests short and readable. */
public final class TestData {

    public static final LocalDateTime BASE_TIME = LocalDateTime.of(2026, 12, 1, 9, 0);

    private TestData() {
    }

    public static Activity activity(int id, String title, LocalDate date, int minutes,
                                    Priority priority, ActivityStatus status) {
        return new Activity(id, title, "Description of " + title, 1, date, minutes, priority, status,
                Activity.NO_GOAL, BASE_TIME.plusMinutes(id), false);
    }

    public static Activity activity(int id, String title, LocalDate date, int minutes) {
        return activity(id, title, date, minutes, Priority.MEDIUM, ActivityStatus.PLANNED);
    }

    public static User user(String username) {
        return new User(username, "Test " + username, "c2FsdA==", "aGFzaA==", 1, BASE_TIME);
    }
}
