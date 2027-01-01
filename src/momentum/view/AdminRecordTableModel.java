package momentum.view;

import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableColumnModel;

import momentum.components.StyledTable;
import momentum.components.StyledTable.TitleCell;
import momentum.model.Activity;
import momentum.model.ActivityRecord;
import momentum.util.DateUtil;

/**
 * Adapts activity records of several accounts to a JTable. The owner has its own column,
 * because record numbers are only unique within one account.
 */
class AdminRecordTableModel extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    static final int COL_ID = 0;
    static final int COL_OWNER = 1;
    static final int COL_TITLE = 2;
    static final int COL_CATEGORY = 3;
    static final int COL_DATE = 4;
    static final int COL_DURATION = 5;
    static final int COL_PRIORITY = 6;
    static final int COL_STATUS = 7;

    private static final String[] COLUMNS =
            {"ID", "Owner", "Title", "Category", "Date", "Duration", "Priority", "Status"};

    private transient List<ActivityRecord> rows = new ArrayList<>();

    void setRows(List<ActivityRecord> newRows) {
        rows = new ArrayList<>(newRows);
        fireTableDataChanged();
    }

    ActivityRecord getRecordAt(int row) {
        return row >= 0 && row < rows.size() ? rows.get(row) : null;
    }

    /** Row of this record, or -1 if it is null or not displayed. */
    int rowOf(ActivityRecord record) {
        for (int i = 0; record != null && i < rows.size(); i++) {
            if (rows.get(i).is(record.owner(), record.activity().getId())) {
                return i;
            }
        }
        return -1;
    }

    @Override
    public int getRowCount() {
        return rows.size();
    }

    @Override
    public int getColumnCount() {
        return COLUMNS.length;
    }

    @Override
    public String getColumnName(int column) {
        return COLUMNS[column];
    }

    @Override
    public Object getValueAt(int row, int column) {
        ActivityRecord record = rows.get(row);
        Activity activity = record.activity();
        return switch (column) {
            case COL_ID -> String.valueOf(activity.getId());
            case COL_OWNER -> "@" + record.owner();
            case COL_TITLE -> new TitleCell(activity.getTitle(), activity.isSample());
            case COL_CATEGORY -> record.categoryName();
            case COL_DATE -> activity.getDate().format(DateUtil.SHORT);
            case COL_DURATION -> DateUtil.formatMinutes(activity.getDurationMinutes());
            case COL_PRIORITY -> activity.getPriority();
            case COL_STATUS -> activity.getStatus();
            default -> "";
        };
    }

    /** Creates a styled table for this model with renderers and sensible column widths. */
    StyledTable createTable(String accessibleName) {
        StyledTable table = new StyledTable(this);
        TableColumnModel columns = table.getColumnModel();
        columns.getColumn(COL_ID).setCellRenderer(StyledTable.textRenderer(true));
        columns.getColumn(COL_OWNER).setCellRenderer(StyledTable.textRenderer(false));
        columns.getColumn(COL_TITLE).setCellRenderer(StyledTable.titleRenderer());
        columns.getColumn(COL_CATEGORY).setCellRenderer(StyledTable.textRenderer(false));
        columns.getColumn(COL_DATE).setCellRenderer(StyledTable.textRenderer(true));
        columns.getColumn(COL_DURATION).setCellRenderer(StyledTable.numberRenderer());
        columns.getColumn(COL_PRIORITY).setCellRenderer(StyledTable.priorityRenderer());
        columns.getColumn(COL_STATUS).setCellRenderer(StyledTable.statusRenderer());
        columns.getColumn(COL_ID).setMaxWidth(72);
        table.setColumnWidth(COL_ID, 56, 48);
        table.setColumnWidth(COL_OWNER, 130, 88);
        table.setColumnWidth(COL_TITLE, 290, 110);
        table.setColumnWidth(COL_CATEGORY, 150, 84);
        table.setColumnWidth(COL_DATE, 116, 108);
        table.setColumnWidth(COL_DURATION, 92, 82);
        table.setColumnWidth(COL_PRIORITY, 104, 92);
        table.setColumnWidth(COL_STATUS, 132, 126);
        table.setHeaderAlignment(COL_DURATION, SwingConstants.RIGHT);
        table.getAccessibleContext().setAccessibleName(accessibleName);
        return table;
    }
}
