package momentum.controller;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import momentum.model.ActivityRecord;
import momentum.model.Category;
import momentum.util.SortUtil;

/**
 * Filters, searches and sorts the activity records of all accounts for the Admin Console.
 * Changing a record goes through {@link AdminData#activitiesOf(String)}, the controller of
 * the account that owns it, so a record can never move to another account.
 */
public class RecordManagementController {

    private final AdminData data;
    private final Clock clock;

    public RecordManagementController(AdminData data, Clock clock) {
        this.data = data;
        this.clock = clock;
    }

    public int countRecords() {
        return data.getAllRecords().size();
    }

    /** Category names in use by one account, or by any account when {@code owner} is null, A to Z. */
    public List<String> getCategoryNames(String owner) {
        Set<String> seen = new HashSet<>(); // the same name in two accounts is listed once
        List<String> names = new ArrayList<>();
        for (String username : data.getOwners()) {
            if (owner == null || owner.equals(username)) {
                for (Category category : data.categoriesOf(username).getCategories()) {
                    if (seen.add(Category.normalize(category.getName()))) {
                        names.add(category.getName());
                    }
                }
            }
        }
        return SortUtil.mergeSort(names, String.CASE_INSENSITIVE_ORDER);
    }

    /**
     * Filters all records in one pass, then searches and sorts them with the same binary
     * search, linear search and merge sort as the Activities page.
     */
    public QueryResult<ActivityRecord> query(RecordQuery query) {
        List<ActivityRecord> all = data.getAllRecords();
        LocalDate today = LocalDate.now(clock);
        String category = query.category() == null ? null : Category.normalize(query.category());
        List<ActivityRecord> filtered = new ArrayList<>();
        for (ActivityRecord record : all) {
            boolean ownerOk = query.owner() == null || record.owner().equals(query.owner());
            boolean categoryOk = category == null || Category.normalize(record.categoryName()).equals(category);
            boolean statusOk = query.details().status() == null
                    || record.activity().getStatus() == query.details().status();
            if (ownerOk && categoryOk && statusOk && query.dates().includes(record.activity().getDate(), today)) {
                filtered.add(record);
            }
        }
        return SearchPipeline.run(filtered, ActivityRecord::activity, query.details(), all.size());
    }
}
