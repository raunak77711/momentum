package momentum.util;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import momentum.TestSpec;
import momentum.model.ActivityStatus;

class ValidatorTest {

    private static final LocalDate TODAY = LocalDate.of(2026, 12, 22);

    private static String messageOf(Runnable action) {
        ValidationException e = assertThrows(ValidationException.class, action::run);
        return e.getMessage();
    }

    @Test
    @DisplayName("TC-VAL-01 Empty activity title is rejected with a clear message")
    @TestSpec(input = "Title '   '",
            expected = "\"Activity title cannot be empty.\"")
    void emptyTitle() {
        assertEquals("Activity title cannot be empty.", messageOf(() -> Validator.validateTitle("   ")));
    }

    @Test
    @DisplayName("TC-VAL-02 Title is trimmed and limited to 80 characters")
    @TestSpec(input = "'  Read  '; a title of 81 characters",
            expected = "'Read'; message mentions the 80-character limit")
    void titleTrimAndLength() {
        assertEquals("Read", Validator.validateTitle("  Read  "));
        assertTrue(messageOf(() -> Validator.validateTitle("x".repeat(81))).contains("80 characters"));
    }

    @Test
    @DisplayName("TC-VAL-03 Non-numeric duration (NumberFormatException) gives a friendly message")
    @TestSpec(input = "Duration 'abc' and '1.5'",
            expected = "Message starting \"Duration must be a valid non-negative whole number\"")
    void durationNotANumber() {
        assertTrue(messageOf(() -> Validator.parseDuration("abc")).startsWith(
                "Duration must be a valid non-negative whole number"));
        assertTrue(messageOf(() -> Validator.parseDuration("1.5")).contains("whole number"));
    }

    @Test
    @DisplayName("TC-VAL-04 Negative duration is rejected")
    @TestSpec(input = "Duration '-5' and '-99999999999'",
            expected = "\"... Negative values are not allowed\"")
    void durationNegative() {
        assertTrue(messageOf(() -> Validator.parseDuration("-5")).contains("Negative values are not allowed"));
        assertTrue(messageOf(() -> Validator.parseDuration("-99999999999")).contains("Negative"));
    }

    @Test
    @DisplayName("TC-VAL-05 Duration accepts 0 to 1440 and trims spaces")
    @TestSpec(input = "'0', ' 45 ', '1440', '1441', '99999999999', ''",
            expected = "0, 45 and 1440 accepted; above 1440 rejected; empty: 'Duration is required'")
    void durationRange() {
        assertEquals(0, Validator.parseDuration("0"));
        assertEquals(45, Validator.parseDuration(" 45 "));
        assertEquals(1440, Validator.parseDuration("1440"));
        assertTrue(messageOf(() -> Validator.parseDuration("1441")).contains("1440 minutes"));
        assertTrue(messageOf(() -> Validator.parseDuration("99999999999")).contains("1440 minutes"));
        assertTrue(messageOf(() -> Validator.parseDuration("")).startsWith("Duration is required"));
    }

    @Test
    @DisplayName("TC-VAL-06 Letters in the year field are reported with guidance")
    @TestSpec(input = "Date '20a6-12-01'",
            expected = "Message about the year: digits only, for example 2026")
    void dateYearLetters() {
        String message = messageOf(() -> Validator.parseDate("20a6-12-01", "date", "Activity date"));
        assertTrue(message.contains("year"));
        assertTrue(message.contains("digits only"));
        assertTrue(message.contains("2026"));
    }

    @Test
    @DisplayName("TC-VAL-07 Invalid month, invalid day and wrong format are each explained")
    @TestSpec(input = "'2026-13-01', '2026-12-32', '22/12/2026', ''",
            expected = "Separate month, day, format (YYYY-MM-DD) and required messages")
    void dateParts() {
        assertTrue(messageOf(() -> Validator.parseDate("2026-13-01", "date", "Activity date")).contains("month"));
        assertTrue(messageOf(() -> Validator.parseDate("2026-12-32", "date", "Activity date")).contains("day"));
        assertTrue(messageOf(() -> Validator.parseDate("22/12/2026", "date", "Activity date")).contains("YYYY-MM-DD"));
        assertTrue(messageOf(() -> Validator.parseDate("", "date", "Activity date")).contains("required"));
    }

    @Test
    @DisplayName("TC-VAL-08 Impossible calendar date (DateTimeParseException) is rejected")
    @TestSpec(input = "'2026-02-30', '2028-02-29', '2026-3-5'",
            expected = "First rejected as not a real calendar date; leap day and short form accepted")
    void dateNotReal() {
        assertTrue(messageOf(() -> Validator.parseDate("2026-02-30", "date", "Activity date"))
                .contains("not a real calendar date"));
        assertEquals(LocalDate.of(2028, 2, 29), Validator.parseDate("2028-02-29", "date", "Activity date"));
        assertEquals(LocalDate.of(2026, 3, 5), Validator.parseDate("2026-3-5", "date", "Activity date"));
    }

    @Test
    @DisplayName("TC-VAL-09 Activity dates outside 2000-01-01 .. today+1 year are rejected")
    @TestSpec(input = "1999-12-31; today + 1 year + 1 day; today + 1 year (today = 2026-12-22)",
            expected = "First two rejected (before 2000 / more than one year ahead); last accepted")
    void activityDateRange() {
        assertTrue(messageOf(() -> Validator.validateActivityDate(LocalDate.of(1999, 12, 31),
                ActivityStatus.PLANNED, TODAY)).contains("2000"));
        assertTrue(messageOf(() -> Validator.validateActivityDate(TODAY.plusYears(1).plusDays(1),
                ActivityStatus.PLANNED, TODAY)).contains("one year"));
        Validator.validateActivityDate(TODAY.plusYears(1), ActivityStatus.PLANNED, TODAY);
    }

    @Test
    @DisplayName("TC-VAL-10 A completed activity cannot be dated in the future")
    @TestSpec(input = "Completed activity dated tomorrow; completed activity dated today",
            expected = "Tomorrow rejected; today accepted")
    void completedNotInFuture() {
        assertTrue(messageOf(() -> Validator.validateActivityDate(TODAY.plusDays(1), ActivityStatus.COMPLETED,
                TODAY)).startsWith("A completed activity cannot be dated in the future"));
        Validator.validateActivityDate(TODAY, ActivityStatus.COMPLETED, TODAY);
    }

    @Test
    @DisplayName("TC-VAL-11 Category names are cleaned and checked")
    @TestSpec(input = "'  Creative    Work ', '  ', 'Fit<ness>'",
            expected = "'Creative Work'; empty-name message; invalid-characters message")
    void categoryNames() {
        assertEquals("Creative Work", Validator.validateCategoryName("  Creative    Work "));
        assertEquals("Category name cannot be empty.", messageOf(() -> Validator.validateCategoryName("  ")));
        assertTrue(messageOf(() -> Validator.validateCategoryName("Fit<ness>")).contains("can only contain"));
    }

    @Test
    @DisplayName("TC-VAL-12 Registration: username rules")
    @TestSpec(input = "'  Raunak_77 ', '', 'a b c', 'ab', '7raunak', 'rau#nak'",
            expected = "'raunak_77'; then required, no spaces, 3 to 20 characters, must start with a letter, allowed characters")
    void usernameRules() {
        assertEquals("raunak_77", Validator.validateUsername("  Raunak_77 "));
        assertEquals("Username is required.", messageOf(() -> Validator.validateUsername("")));
        assertEquals("Username cannot contain spaces.", messageOf(() -> Validator.validateUsername("a b c")));
        assertTrue(messageOf(() -> Validator.validateUsername("ab")).contains("3 to 20"));
        assertTrue(messageOf(() -> Validator.validateUsername("7raunak")).contains("start with a letter"));
        assertTrue(messageOf(() -> Validator.validateUsername("rau#nak")).contains("can only use"));
    }

    @Test
    @DisplayName("TC-VAL-13 Registration: full name cannot contain numbers")
    @TestSpec(input = "'Raunak 7', ' ', ' Anna-Marie   O'Neil ', a Devanagari name",
            expected = "Digits and empty rejected; hyphen, apostrophe and non-Latin names accepted")
    void displayNameRules() {
        assertEquals("Full name cannot contain numbers.", messageOf(() -> Validator.validateDisplayName("Raunak 7")));
        assertEquals("Full name is required.", messageOf(() -> Validator.validateDisplayName(" ")));
        assertEquals("Anna-Marie O'Neil", Validator.validateDisplayName(" Anna-Marie   O'Neil "));
        assertEquals("राउनक", Validator.validateDisplayName("राउनक"));
    }

    @Test
    @DisplayName("TC-VAL-14 Registration: password strength and confirmation")
    @TestSpec(input = "'abc1'; 'abcdefgh'; 'abcdefg1' confirmed as 'abcdefg2'",
            expected = "Too short; needs a letter and a number; \"Passwords do not match.\" on the confirmation field")
    void passwordRules() {
        assertTrue(messageOf(() -> Validator.validatePassword("abc1".toCharArray(), "abc1".toCharArray()))
                .contains("at least 8"));
        assertTrue(messageOf(() -> Validator.validatePassword("abcdefgh".toCharArray(), "abcdefgh".toCharArray()))
                .contains("one letter and one number"));
        ValidationException mismatch = assertThrows(ValidationException.class,
                () -> Validator.validatePassword("abcdefg1".toCharArray(), "abcdefg2".toCharArray()));
        assertEquals("Passwords do not match.", mismatch.getMessage());
        assertEquals(Validator.FIELD_CONFIRM_PASSWORD, mismatch.getField());
        Validator.validatePassword("abcdefg1".toCharArray(), "abcdefg1".toCharArray());
    }

    @Test
    @DisplayName("TC-VAL-15 ValidationException is an IllegalArgumentException that names the field")
    @TestSpec(input = "Duration 'x'",
            expected = "The exception is an IllegalArgumentException that names the duration field")
    void exceptionType() {
        IllegalArgumentException e = assertThrows(IllegalArgumentException.class, () -> Validator.parseDuration("x"));
        assertEquals(Validator.FIELD_DURATION, ((ValidationException) e).getField());
    }
}
