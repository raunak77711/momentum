package momentum.controller;

import java.time.LocalDate;

import momentum.util.DateUtil;

/**
 * What the Admin Console's Activity Records page shows: its own filters plus the same search
 * and sort choices as the Activities page.
 *
 * @param owner    only this account, or null for all accounts
 * @param category only categories with this name, or null for all. Each account has its own
 *                 list, so categories of different accounts are matched by name
 * @param dates    only activities in this period
 * @param details  status filter, search text and sort order
 */
public record RecordQuery(String owner, String category, DateFilter dates, ActivityQuery details) {

    /** Periods for the date filter. A single day is found with an exact date search. */
    public enum DateFilter {
        ANY("Any date"),
        TODAY("Today"),
        THIS_WEEK("This week"),
        THIS_MONTH("This month"),
        LAST_30_DAYS("Last 30 days"),
        UPCOMING("After today");

        private final String label;

        DateFilter(String label) {
            this.label = label;
        }

        /** True when the date falls in this period, seen from {@code today}. */
        public boolean includes(LocalDate date, LocalDate today) {
            return switch (this) {
                case ANY -> true;
                case TODAY -> date.equals(today);
                case THIS_WEEK -> DateUtil.isWithin(date, DateUtil.startOfWeek(today), DateUtil.endOfWeek(today));
                case THIS_MONTH -> DateUtil.isWithin(date, DateUtil.startOfMonth(today), DateUtil.endOfMonth(today));
                case LAST_30_DAYS -> DateUtil.isWithin(date, today.minusDays(29), today);
                case UPCOMING -> date.isAfter(today);
            };
        }

        @Override
        public String toString() {
            return label;
        }
    }

    /** Every record, newest date first. */
    public static RecordQuery showAll() {
        return new RecordQuery(null, null, DateFilter.ANY, ActivityQuery.showAll());
    }

    /** True when a filter or a search hides some of the records. */
    public boolean isFiltering() {
        return owner != null || category != null || dates != DateFilter.ANY || details.status() != null
                || details.hasSearch();
    }
}
