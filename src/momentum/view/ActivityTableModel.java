package momentum.view;

import java.util.ArrayList;
import java.util.List;

import javax.swing.SwingConstants;
import javax.swing.table.AbstractTableModel;
import javax.swing.table.TableColumnModel;

import momentum.components.StyledTable;
import momentum.components.StyledTable.TitleCell;
import momentum.controller.ActivityController;
import momentum.model.Activity;
import momentum.util.DateUtil;

/**
 * Adapts a list of activities to a JTable. The table shows exactly the rows it is given,
 * in the given order: searching and sorting are done by the controller with the
 * coursework algorithms, not by a JTable row sorter.
 */
public class ActivityTableModel extends AbstractTableModel {

    private static final long serialVersionUID = 1L;

    public static final int COL_ID = 0;
    public static final int COL_TITLE = 1;
    public static final int COL_CATEGORY = 2;
    public static final int COL_DATE = 3;
    public static final int COL_DURATION = 4;
    public static final int COL_PRIORITY = 5;
    public static final int COL_STATUS = 6;

    private static final String[] COLUMNS = {"ID", "Title", "Category", "Date", "Duration", "Priority", "Status"};

    private final transient ActivityController controller;
    private transient List<Activity> rows = new ArrayList<>();

    public ActivityTableModel(ActivityController controller) {
        this.controller = controller;
    }

    public void setRows(List<Activity> newRows) {
        rows = new ArrayList<>(newRows);
        fireTableDataChanged();
    }

    public Activity getActivityAt(int row) {
        return row >= 0 && row < rows.size() ? rows.get(row) : null;
    }

    /** Row of the activity with this id, or -1 if it is not displayed. */
    public int rowOf(int activityId) {
        for (int i = 0; i < rows.size(); i++) {
            if (rows.get(i).getId() == activityId) {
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
        Activity activity = rows.get(row);
        return switch (column) {
            case COL_ID -> String.valueOf(activity.getId());
            case COL_TITLE -> new TitleCell(activity.getTitle(), activity.isSample());
            case COL_CATEGORY -> controller.getCategoryName(activity.getCategoryId());
            case COL_DATE -> activity.getDate().format(DateUtil.SHORT);
            case COL_DURATION -> DateUtil.formatMinutes(activity.getDurationMinutes());
            case COL_PRIORITY -> activity.getPriority();
            case COL_STATUS -> activity.getStatus();
            default -> "";
        };
    }

    @Override
    public boolean isCellEditable(int row, int column) {
        return false;
    }

    /** Creates a styled table for this model with renderers and sensible column widths. */
    public StyledTable createTable() {
        StyledTable table = new StyledTable(this);
        TableColumnModel columns = table.getColumnModel();
        columns.getColumn(COL_ID).setCellRenderer(StyledTable.textRenderer(true));
        columns.getColumn(COL_TITLE).setCellRenderer(StyledTable.titleRenderer());
        columns.getColumn(COL_CATEGORY).setCellRenderer(StyledTable.textRenderer(false));
        columns.getColumn(COL_DATE).setCellRenderer(StyledTable.textRenderer(true));
        columns.getColumn(COL_DURATION).setCellRenderer(StyledTable.numberRenderer());
        columns.getColumn(COL_PRIORITY).setCellRenderer(StyledTable.priorityRenderer());
        columns.getColumn(COL_STATUS).setCellRenderer(StyledTable.statusRenderer());
        // minimum widths keep dates and badges readable; the title column absorbs the rest
        table.setColumnWidth(COL_ID, 60, 52);
        columns.getColumn(COL_ID).setMaxWidth(72);
        table.setColumnWidth(COL_TITLE, 300, 120);
        table.setColumnWidth(COL_CATEGORY, 150, 96);
        table.setColumnWidth(COL_DATE, 116, 112);
        table.setColumnWidth(COL_DURATION, 92, 84);
        table.setColumnWidth(COL_PRIORITY, 104, 92);
        table.setColumnWidth(COL_STATUS, 132, 128);
        table.setHeaderAlignment(COL_DURATION, SwingConstants.RIGHT);
        table.getAccessibleContext().setAccessibleName("Activities");
        return table;
    }

    /** Hides a column from a table created by {@link #createTable()} (the model keeps it). */
    public static void hideColumn(StyledTable table, int modelColumn) {
        TableColumnModel columns = table.getColumnModel();
        for (int i = 0; i < columns.getColumnCount(); i++) {
            if (columns.getColumn(i).getModelIndex() == modelColumn) {
                columns.removeColumn(columns.getColumn(i));
                return;
            }
        }
    }
}
