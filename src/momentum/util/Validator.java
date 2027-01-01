package momentum.util;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.Locale;
import java.util.regex.Pattern;

import momentum.model.ActivityStatus;

/**
 * Central input validation. Every method either returns a clean value or throws a
 * {@link ValidationException} with a specific message the user can act on.
 * <p>
 * Documented ranges:
 * <ul>
 *   <li>Activity dates: from 1 January 2000 to one year after today.</li>
 *   <li>Completed activities: not later than today.</li>
 *   <li>Goal target dates: from 1 January 2000 to ten years after today.</li>
 *   <li>Duration: whole minutes from 0 to 1,440 (24 hours).</li>
 * </ul>
 */
public final class Validator {

    // field names reported with each ValidationException
    public static final String FIELD_TITLE = "title";
    public static final String FIELD_DESCRIPTION = "description";
    public static final String FIELD_CATEGORY = "category";
    public static final String FIELD_DATE = "date";
    public static final String FIELD_DURATION = "duration";
    public static final String FIELD_GOAL = "goal";
    public static final String FIELD_NAME = "name";
    public static final String FIELD_TARGET_DATE = "targetDate";
    public static final String FIELD_USERNAME = "username";
    public static final String FIELD_DISPLAY_NAME = "displayName";
    public static final String FIELD_PASSWORD = "password";
    public static final String FIELD_CONFIRM_PASSWORD = "confirmPassword";
    public static final String FIELD_SETUP_CODE = "setupCode";

    public static final LocalDate EARLIEST_DATE = LocalDate.of(2000, 1, 1);
    public static final int MAX_DURATION_MINUTES = 1440;
    public static final int TITLE_MAX_LENGTH = 80;
    public static final int DESCRIPTION_MAX_LENGTH = 1000;
    public static final int CATEGORY_MAX_LENGTH = 30;
    public static final int DISPLAY_NAME_MAX_LENGTH = 40;
    public static final int PASSWORD_MIN_LENGTH = 8;
    public static final int PASSWORD_MAX_LENGTH = 64;

    private static final String DATE_HINT = "Use the format YYYY-MM-DD, for example 2026-12-22.";
    private static final Pattern DIGITS = Pattern.compile("\\d+");
    private static final Pattern WHOLE_NUMBER = Pattern.compile("[-+]?\\d+");
    private static final Pattern CATEGORY_CHARS = Pattern.compile("[\\p{L}\\p{N} &'/.\\-]+");
    private static final Pattern USERNAME_CHARS = Pattern.compile("[a-z0-9._\\-]+");
    private static final Pattern NAME_CHARS = Pattern.compile("[\\p{L}\\p{M} .'\\-]+");

    private Validator() {
    }

    // ================================================================ activity fields

    public static String validateTitle(String title) {
        return requireText(title, FIELD_TITLE, "Activity title", TITLE_MAX_LENGTH);
    }

    /** Descriptions are optional; line breaks inside them are kept. */
    public static String validateDescription(String description) {
        String value = description == null ? "" : description.strip();
        if (value.length() > DESCRIPTION_MAX_LENGTH) {
            throw new ValidationException(FIELD_DESCRIPTION,
                    "Description must be " + DESCRIPTION_MAX_LENGTH + " characters or fewer (currently "
                            + value.length() + ").");
        }
        return value;
    }

    /**
     * Converts the duration text to whole minutes. Integer.parseInt throws a
     * NumberFormatException for text such as "abc", "1.5" or "45 min"; it is caught here
     * and turned into a message that explains what to type instead.
     */
    public static int parseDuration(String text) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            throw new ValidationException(FIELD_DURATION,
                    "Duration is required. Enter the number of minutes, for example 45.");
        }
        int minutes;
        try {
            minutes = Integer.parseInt(value);
        } catch (NumberFormatException e) {
            if (WHOLE_NUMBER.matcher(value).matches()) {
                // a whole number, but too long to fit in an int: report it as out of range
                throw new ValidationException(FIELD_DURATION, value.startsWith("-")
                        ? "Duration must be a valid non-negative whole number. Negative values are not allowed."
                        : "Duration cannot be more than " + MAX_DURATION_MINUTES + " minutes (24 hours).");
            }
            throw new ValidationException(FIELD_DURATION,
                    "Duration must be a valid non-negative whole number of minutes, for example 45.");
        }
        if (minutes < 0) {
            throw new ValidationException(FIELD_DURATION,
                    "Duration must be a valid non-negative whole number. Negative values are not allowed.");
        }
        if (minutes > MAX_DURATION_MINUTES) {
            throw new ValidationException(FIELD_DURATION,
                    "Duration cannot be more than " + MAX_DURATION_MINUTES + " minutes (24 hours).");
        }
        return minutes;
    }

    /**
     * Parses a date typed as YYYY-MM-DD and explains exactly which part is wrong.
     * Letters in the year, a month of 13 or a day such as 30 February are each reported
     * separately. The final conversion uses LocalDate.parse with a STRICT formatter, whose
     * DateTimeParseException is caught and turned into a readable message.
     *
     * @param label how the field is called in messages, e.g. "Activity date"
     */
    public static LocalDate parseDate(String text, String field, String label) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            throw new ValidationException(field, label + " is required. " + DATE_HINT);
        }
        String[] parts = value.split("-", -1);
        if (parts.length != 3) {
            throw new ValidationException(field, label + " must use the format YYYY-MM-DD. " + DATE_HINT);
        }
        String year = parts[0];
        String month = parts[1];
        String day = parts[2];
        if (!DIGITS.matcher(year).matches()) {
            throw new ValidationException(field,
                    "The year in " + lower(label) + " must contain digits only (you typed \"" + year
                            + "\"). Enter a four-digit year such as 2026.");
        }
        if (year.length() != 4) {
            throw new ValidationException(field,
                    "The year in " + lower(label) + " must have four digits, for example 2026.");
        }
        if (!DIGITS.matcher(month).matches() || month.length() > 2
                || Integer.parseInt(month) < 1 || Integer.parseInt(month) > 12) {
            throw new ValidationException(field,
                    "The month in " + lower(label) + " must be a number from 01 to 12.");
        }
        if (!DIGITS.matcher(day).matches() || day.length() > 2
                || Integer.parseInt(day) < 1 || Integer.parseInt(day) > 31) {
            throw new ValidationException(field,
                    "The day in " + lower(label) + " must be a number from 01 to 31.");
        }
        String normalised = year + "-" + pad(month) + "-" + pad(day);
        try {
            return LocalDate.parse(normalised, DateUtil.ISO);
        } catch (DateTimeParseException e) {
            throw new ValidationException(field,
                    normalised + " is not a real calendar date (that month does not have day "
                            + Integer.parseInt(day) + "). " + DATE_HINT);
        }
    }

    /**
     * Checks that an activity date is inside the supported range and that a completed
     * activity is not dated in the future.
     */
    public static void validateActivityDate(LocalDate date, ActivityStatus status, LocalDate today) {
        LocalDate latest = today.plusYears(1);
        if (date.isBefore(EARLIEST_DATE)) {
            throw new ValidationException(FIELD_DATE, "Activity date cannot be earlier than 1 January 2000.");
        }
        if (date.isAfter(latest)) {
            throw new ValidationException(FIELD_DATE,
                    "Activity date cannot be more than one year ahead (latest allowed: "
                            + latest.format(DateUtil.SHORT) + ").");
        }
        if (status == ActivityStatus.COMPLETED && date.isAfter(today)) {
            throw new ValidationException(FIELD_DATE,
                    "A completed activity cannot be dated in the future. Change the date to today or "
                            + "earlier, or set the status to Planned.");
        }
    }

    public static void validateGoalTargetDate(LocalDate date, LocalDate today) {
        LocalDate latest = today.plusYears(10);
        if (date.isBefore(EARLIEST_DATE)) {
            throw new ValidationException(FIELD_TARGET_DATE, "Target date cannot be earlier than 1 January 2000.");
        }
        if (date.isAfter(latest)) {
            throw new ValidationException(FIELD_TARGET_DATE,
                    "Target date cannot be more than ten years ahead (latest allowed: "
                            + latest.format(DateUtil.SHORT) + ").");
        }
    }

    // ================================================================ categories, goals, milestones

    /** Returns the cleaned name: trimmed, with inner runs of spaces collapsed to one. */
    public static String validateCategoryName(String name) {
        String value = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (value.isEmpty()) {
            throw new ValidationException(FIELD_NAME, "Category name cannot be empty.");
        }
        if (value.length() > CATEGORY_MAX_LENGTH) {
            throw new ValidationException(FIELD_NAME,
                    "Category name must be " + CATEGORY_MAX_LENGTH + " characters or fewer.");
        }
        if (!CATEGORY_CHARS.matcher(value).matches()) {
            throw new ValidationException(FIELD_NAME,
                    "Category name can only contain letters, numbers, spaces and the symbols & - ' / .");
        }
        return value;
    }

    public static String validateGoalTitle(String title) {
        return requireText(title, FIELD_TITLE, "Goal title", TITLE_MAX_LENGTH);
    }

    public static String validateMilestoneTitle(String title) {
        return requireText(title, FIELD_TITLE, "Milestone title", TITLE_MAX_LENGTH);
    }

    // ================================================================ accounts

    /** Returns the username in lower case. */
    public static String validateUsername(String username) {
        String value = username == null ? "" : username.trim().toLowerCase(Locale.ROOT);
        if (value.isEmpty()) {
            throw new ValidationException(FIELD_USERNAME, "Username is required.");
        }
        if (value.contains(" ")) {
            throw new ValidationException(FIELD_USERNAME, "Username cannot contain spaces.");
        }
        if (value.length() < 3 || value.length() > 20) {
            throw new ValidationException(FIELD_USERNAME, "Username must be 3 to 20 characters long.");
        }
        if (value.charAt(0) < 'a' || value.charAt(0) > 'z') {
            throw new ValidationException(FIELD_USERNAME, "Username must start with a letter (a-z).");
        }
        if (!USERNAME_CHARS.matcher(value).matches()) {
            throw new ValidationException(FIELD_USERNAME,
                    "Username can only use letters a-z, numbers, dots, hyphens and underscores.");
        }
        if (value.endsWith(".")) {
            // Windows ignores a dot at the end of a folder name: "sam." would open the folder of "sam"
            throw new ValidationException(FIELD_USERNAME, "Username cannot end with a dot.");
        }
        return value;
    }

    public static String validateDisplayName(String name) {
        String value = name == null ? "" : name.trim().replaceAll("\\s+", " ");
        if (value.isEmpty()) {
            throw new ValidationException(FIELD_DISPLAY_NAME, "Full name is required.");
        }
        if (value.length() > DISPLAY_NAME_MAX_LENGTH) {
            throw new ValidationException(FIELD_DISPLAY_NAME,
                    "Full name must be " + DISPLAY_NAME_MAX_LENGTH + " characters or fewer.");
        }
        for (char c : value.toCharArray()) {
            if (Character.isDigit(c)) {
                throw new ValidationException(FIELD_DISPLAY_NAME, "Full name cannot contain numbers.");
            }
        }
        if (!NAME_CHARS.matcher(value).matches()) {
            throw new ValidationException(FIELD_DISPLAY_NAME,
                    "Full name can only contain letters, spaces, apostrophes, hyphens and full stops.");
        }
        return value;
    }

    public static void validatePassword(char[] password, char[] confirmation) {
        if (password == null || password.length == 0) {
            throw new ValidationException(FIELD_PASSWORD, "Password is required.");
        }
        if (password.length < PASSWORD_MIN_LENGTH) {
            throw new ValidationException(FIELD_PASSWORD,
                    "Password must be at least " + PASSWORD_MIN_LENGTH + " characters long.");
        }
        if (password.length > PASSWORD_MAX_LENGTH) {
            throw new ValidationException(FIELD_PASSWORD,
                    "Password must be " + PASSWORD_MAX_LENGTH + " characters or fewer.");
        }
        boolean hasLetter = false;
        boolean hasDigit = false;
        for (char c : password) {
            hasLetter |= Character.isLetter(c);
            hasDigit |= Character.isDigit(c);
        }
        if (!hasLetter || !hasDigit) {
            throw new ValidationException(FIELD_PASSWORD,
                    "Password must contain at least one letter and one number.");
        }
        if (confirmation == null || !java.util.Arrays.equals(password, confirmation)) {
            throw new ValidationException(FIELD_CONFIRM_PASSWORD, "Passwords do not match.");
        }
    }

    // ================================================================ helpers

    private static String requireText(String text, String field, String label, int maxLength) {
        String value = text == null ? "" : text.trim();
        if (value.isEmpty()) {
            throw new ValidationException(field, label + " cannot be empty.");
        }
        if (value.length() > maxLength) {
            throw new ValidationException(field, label + " must be " + maxLength + " characters or fewer.");
        }
        return value;
    }

    private static String pad(String twoDigitsOrLess) {
        return twoDigitsOrLess.length() == 1 ? "0" + twoDigitsOrLess : twoDigitsOrLess;
    }

    private static String lower(String label) {
        return label.substring(0, 1).toLowerCase(Locale.ROOT) + label.substring(1);
    }
}
