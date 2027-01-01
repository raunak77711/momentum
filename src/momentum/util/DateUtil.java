package momentum.util;

import java.text.NumberFormat;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.time.temporal.TemporalAdjusters;
import java.util.Locale;

/**
 * Date and duration helpers shared by controllers and views.
 * <p>
 * Period definitions used everywhere in Momentum:
 * <ul>
 *   <li><b>This week</b> = Monday to Sunday of the week that contains today (ISO week).</li>
 *   <li><b>This month</b> = the 1st to the last day of the current calendar month.</li>
 * </ul>
 */
public final class DateUtil {

    /** Storage and input format, e.g. 2026-12-22. STRICT rejects 2026-02-30. */
    public static final DateTimeFormatter ISO =
            DateTimeFormatter.ofPattern("uuuu-MM-dd", Locale.ENGLISH).withResolverStyle(ResolverStyle.STRICT);

    /** e.g. 22 Dec 2026 */
    public static final DateTimeFormatter SHORT = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.ENGLISH);

    /** e.g. Tuesday, 22 December 2026 */
    public static final DateTimeFormatter LONG = DateTimeFormatter.ofPattern("EEEE, d MMMM yyyy", Locale.ENGLISH);

    /** e.g. 22 Dec (used for week ranges) */
    public static final DateTimeFormatter DAY_MONTH = DateTimeFormatter.ofPattern("d MMM", Locale.ENGLISH);

    /** e.g. December 2026 */
    public static final DateTimeFormatter MONTH_YEAR = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    /** e.g. 22 Dec 2026, 14:05 */
    public static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("d MMM yyyy, HH:mm", Locale.ENGLISH);

    private DateUtil() {
    }

    public static LocalDate startOfWeek(LocalDate date) {
        return date.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
    }

    public static LocalDate endOfWeek(LocalDate date) {
        return startOfWeek(date).plusDays(6);
    }

    public static LocalDate startOfMonth(LocalDate date) {
        return date.withDayOfMonth(1);
    }

    public static LocalDate endOfMonth(LocalDate date) {
        return date.with(TemporalAdjusters.lastDayOfMonth());
    }

    /** True when start <= date <= end. */
    public static boolean isWithin(LocalDate date, LocalDate start, LocalDate end) {
        return !date.isBefore(start) && !date.isAfter(end);
    }

    /** 0 -> "0m", 45 -> "45m", 120 -> "2h", 135 -> "2h 15m", 75000 -> "1,250h". */
    public static String formatMinutes(int minutes) {
        if (minutes < 60) {
            return minutes + "m";
        }
        int hours = minutes / 60;
        int rest = minutes % 60;
        String hourText = NumberFormat.getIntegerInstance(Locale.ENGLISH).format(hours) + "h";
        return rest == 0 ? hourText : hourText + " " + rest + "m";
    }

    /** "Good morning" before 12:00, "Good afternoon" before 17:00, otherwise "Good evening". */
    public static String greeting(LocalTime time) {
        if (time.getHour() < 12) {
            return "Good morning";
        }
        if (time.getHour() < 17) {
            return "Good afternoon";
        }
        return "Good evening";
    }

    /** "Today", "Yesterday", "Tomorrow" or a short date. */
    public static String relativeDay(LocalDate date, LocalDate today) {
        if (date.equals(today)) {
            return "Today";
        }
        if (date.equals(today.minusDays(1))) {
            return "Yesterday";
        }
        if (date.equals(today.plusDays(1))) {
            return "Tomorrow";
        }
        return date.format(SHORT);
    }

    /** Phrase for use inside a sentence: "today", "yesterday", "tomorrow" or "on 22 Dec 2026". */
    public static String relativePhrase(LocalDate date, LocalDate today) {
        String relative = relativeDay(date, today);
        return relative.equals(date.format(SHORT)) ? "on " + relative : relative.toLowerCase(Locale.ENGLISH);
    }

    /** True when {@link #relativeDay} would say Today, Yesterday or Tomorrow. */
    public static boolean isNearToday(LocalDate date, LocalDate today) {
        return Math.abs(date.toEpochDay() - today.toEpochDay()) <= 1;
    }

    /** "Mon 21 – Sun 27 Dec" style label of the week containing {@code date}. */
    public static String weekRange(LocalDate date) {
        LocalDate start = startOfWeek(date);
        LocalDate end = endOfWeek(date);
        DateTimeFormatter day = DateTimeFormatter.ofPattern("EEE d", Locale.ENGLISH);
        String startText = start.getMonth() == end.getMonth() ? start.format(day) : start.format(day) + " "
                + start.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH));
        return startText + " \u2013 " + end.format(day) + " " + end.format(DateTimeFormatter.ofPattern("MMM", Locale.ENGLISH));
    }
}
