package momentum.controller;

import java.nio.file.Path;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import momentum.model.ActivityStatus;
import momentum.model.Category;
import momentum.model.Priority;
import momentum.model.User;
import momentum.model.Workspace;
import momentum.TestData;
import momentum.util.FileHandler;

/** Shared setup: a fixed clock (Tuesday 22 Dec 2026, 10:00) and an empty workspace. */
final class ControllerTestSupport {

    static final LocalDate TODAY = LocalDate.of(2026, 12, 22);
    static final Clock CLOCK = Clock.fixed(LocalDateTime.of(TODAY, java.time.LocalTime.of(10, 0))
            .toInstant(ZoneOffset.UTC), ZoneOffset.UTC);

    private ControllerTestSupport() {
    }

    static Workspace workspace(String username) {
        User user = TestData.user(username);
        Workspace ws = new Workspace(user);
        ws.addCategory(new Category(ws.takeNextCategoryId(), "Academics"));
        ws.addCategory(new Category(ws.takeNextCategoryId(), "Fitness"));
        return ws;
    }

    static FileHandler files(Path dir) {
        return new FileHandler(dir);
    }

    static ActivityForm form(String title, int categoryId, String date, String minutes, ActivityStatus status) {
        return new ActivityForm(title, "", categoryId, date, minutes, Priority.MEDIUM, status, 0);
    }

    static ActivityForm form(String title, int categoryId, LocalDate date, int minutes, ActivityStatus status) {
        return form(title, categoryId, date.toString(), String.valueOf(minutes), status);
    }
}
