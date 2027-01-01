package momentum.components;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.GridLayout;
import java.awt.event.KeyEvent;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.YearMonth;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.TextStyle;
import java.util.Locale;

import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JTextField;
import javax.swing.KeyStroke;
import javax.swing.SwingConstants;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.LineIcon.Glyph;
import momentum.util.DateUtil;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Date input: the date can be typed as YYYY-MM-DD or picked from a small calendar that
 * opens from the button inside the field (or with Alt+Down). The text is validated by the
 * controller, so typing mistakes get the same clear messages as any other field.
 */
public class DateField extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final DateTimeFormatter MONTH_TITLE = DateTimeFormatter.ofPattern("MMMM yyyy", Locale.ENGLISH);

    private final JTextField text;
    private final JButton calendarButton;
    private final LocalDate today;
    private YearMonth shownMonth;
    private JPopupMenu popup;

    public DateField(LocalDate today) {
        super(new BorderLayout());
        this.today = today;
        setOpaque(false);
        text = Ui.textField("YYYY-MM-DD");
        text.setColumns(10);
        calendarButton = new JButton(new LineIcon(Glyph.CALENDAR, 16, Token.TEXT_SECONDARY));
        calendarButton.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        calendarButton.setToolTipText("Choose a date (Alt+Down)");
        calendarButton.getAccessibleContext().setAccessibleName("Choose a date");
        calendarButton.addActionListener(e -> showCalendar());
        text.putClientProperty(FlatClientProperties.TEXT_FIELD_TRAILING_COMPONENT, calendarButton);
        text.getInputMap().put(KeyStroke.getKeyStroke(KeyEvent.VK_DOWN, KeyEvent.ALT_DOWN_MASK), "openCalendar");
        text.getActionMap().put("openCalendar", new javax.swing.AbstractAction() {
            private static final long serialVersionUID = 1L;

            @Override
            public void actionPerformed(java.awt.event.ActionEvent e) {
                showCalendar();
            }
        });
        add(text, BorderLayout.CENTER);
    }

    public JTextField getTextField() {
        return text;
    }

    public String getText() {
        return text.getText();
    }

    public void setDate(LocalDate date) {
        text.setText(date == null ? "" : date.format(DateUtil.ISO));
    }

    private void showCalendar() {
        LocalDate current = parseOrNull(text.getText());
        shownMonth = YearMonth.from(current != null ? current : today);
        popup = new JPopupMenu();
        popup.setBorder(BorderFactory.createEmptyBorder(10, 10, 10, 10));
        popup.add(buildCalendar(current));
        popup.show(text, 0, text.getHeight() + 4);
    }

    private JComponent buildCalendar(LocalDate selected) {
        JPanel panel = new JPanel(new BorderLayout(0, 8));
        panel.setOpaque(false);

        JPanel header = new JPanel(new BorderLayout());
        header.setOpaque(false);
        JButton previous = Ui.iconButton(Glyph.CHEVRON_LEFT, "Previous month");
        JButton next = Ui.iconButton(Glyph.CHEVRON_RIGHT, "Next month");
        JLabel title = Ui.subheading(shownMonth.format(MONTH_TITLE));
        title.setHorizontalAlignment(SwingConstants.CENTER);
        header.add(previous, BorderLayout.WEST);
        header.add(title, BorderLayout.CENTER);
        header.add(next, BorderLayout.EAST);

        JPanel grid = new JPanel(new GridLayout(0, 7, 2, 2));
        grid.setOpaque(false);
        for (int i = 0; i < 7; i++) {
            DayOfWeek day = DayOfWeek.MONDAY.plus(i);
            JLabel name = Ui.caption(day.getDisplayName(TextStyle.SHORT, Locale.ENGLISH).substring(0, 2));
            name.setHorizontalAlignment(SwingConstants.CENTER);
            grid.add(name);
        }
        int leading = shownMonth.atDay(1).getDayOfWeek().getValue() - 1; // Monday = 0
        for (int i = 0; i < leading; i++) {
            grid.add(new JLabel());
        }
        for (int day = 1; day <= shownMonth.lengthOfMonth(); day++) {
            LocalDate date = shownMonth.atDay(day);
            JButton button = new JButton(String.valueOf(day));
            button.setFont(ThemeManager.font(12.5f));
            button.setPreferredSize(new Dimension(34, 30));
            button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
            if (date.equals(selected)) {
                button.putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
                button.putClientProperty(FlatClientProperties.BUTTON_TYPE, null);
            } else if (date.equals(today)) {
                button.setFont(ThemeManager.semibold(12.5f));
                button.setToolTipText("Today");
            }
            button.addActionListener(e -> {
                setDate(date);
                popup.setVisible(false);
                text.requestFocusInWindow();
            });
            grid.add(button);
        }

        JButton todayButton = Ui.linkButton("Today");
        todayButton.addActionListener(e -> {
            setDate(today);
            popup.setVisible(false);
            text.requestFocusInWindow();
        });
        JPanel footer = new JPanel(new BorderLayout());
        footer.setOpaque(false);
        footer.add(todayButton, BorderLayout.WEST);

        previous.addActionListener(e -> changeMonth(-1, selected));
        next.addActionListener(e -> changeMonth(1, selected));

        panel.add(header, BorderLayout.NORTH);
        panel.add(grid, BorderLayout.CENTER);
        panel.add(footer, BorderLayout.SOUTH);
        return panel;
    }

    private void changeMonth(int delta, LocalDate selected) {
        shownMonth = shownMonth.plusMonths(delta);
        popup.removeAll();
        popup.add(buildCalendar(selected));
        popup.pack();
        popup.revalidate();
        popup.repaint();
    }

    private static LocalDate parseOrNull(String value) {
        try {
            return LocalDate.parse(value.trim(), DateUtil.ISO);
        } catch (DateTimeParseException e) {
            return null; // the calendar simply opens at today's month
        }
    }
}
