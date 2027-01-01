package momentum.components;

import java.awt.Dimension;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.event.KeyAdapter;
import java.awt.event.KeyEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * A row of mutually exclusive options (e.g. Low / Medium / High) in one rounded track.
 * Keyboard: Tab focuses it, Left/Right arrows change the selection.
 *
 * @param <T> type of the option values
 */
public class SegmentedControl<T> extends PaintedComponent {

    private static final long serialVersionUID = 1L;
    private static final int HEIGHT = 36;
    private static final int PADDING = 3;

    private final List<T> options = new ArrayList<>();
    private final List<String> labels = new ArrayList<>();
    private int selected;
    private int hover = -1;
    private final List<Consumer<T>> listeners = new ArrayList<>();

    public SegmentedControl(List<T> options) {
        super(AccessibleRole.PAGE_TAB_LIST);
        for (T option : options) {
            this.options.add(option);
            this.labels.add(option.toString());
        }
        setFocusable(true);
        setFont(ThemeManager.semibold(12.5f));
        MouseAdapter mouse = new MouseAdapter() {
            @Override
            public void mousePressed(MouseEvent e) {
                requestFocusInWindow();
                int index = indexAt(e.getX());
                if (index >= 0) {
                    select(index, true);
                }
            }

            @Override
            public void mouseMoved(MouseEvent e) {
                int index = indexAt(e.getX());
                if (index != hover) {
                    hover = index;
                    repaint();
                }
            }

            @Override
            public void mouseExited(MouseEvent e) {
                hover = -1;
                repaint();
            }
        };
        addMouseListener(mouse);
        addMouseMotionListener(mouse);
        addKeyListener(new KeyAdapter() {
            @Override
            public void keyPressed(KeyEvent e) {
                if (e.getKeyCode() == KeyEvent.VK_LEFT && selected > 0) {
                    select(selected - 1, true);
                } else if (e.getKeyCode() == KeyEvent.VK_RIGHT && selected < options.size() - 1) {
                    select(selected + 1, true);
                }
            }
        });
        addFocusListener(new FocusAdapter() {
            @Override
            public void focusGained(FocusEvent e) {
                repaint();
            }

            @Override
            public void focusLost(FocusEvent e) {
                repaint();
            }
        });
        updateAccessibleName();
    }

    public void addSelectionListener(Consumer<T> listener) {
        listeners.add(listener);
    }

    public T getSelected() {
        return options.get(selected);
    }

    /** Selects an option without notifying the listeners (used when a view fills in its values). */
    public void setSelected(T option) {
        setSelected(option, false);
    }

    /** Selects an option; with {@code notify} the listeners react as if the user had clicked it. */
    public void setSelected(T option, boolean notify) {
        int index = options.indexOf(option);
        if (index >= 0) {
            select(index, notify);
        }
    }

    public List<T> getOptions() {
        return new ArrayList<>(options);
    }

    private void select(int index, boolean notify) {
        boolean changed = index != selected;
        selected = index;
        updateAccessibleName();
        repaint();
        if (notify && changed) {
            for (Consumer<T> listener : listeners) {
                listener.accept(options.get(selected));
            }
        }
    }

    private void updateAccessibleName() {
        getAccessibleContext().setAccessibleDescription("Selected: " + labels.get(selected));
    }

    private int indexAt(int x) {
        Rectangle[] cells = cells();
        for (int i = 0; i < cells.length; i++) {
            if (x >= cells[i].x && x < cells[i].x + cells[i].width) {
                return i;
            }
        }
        return -1;
    }

    /** Segment widths follow the label widths, so the control fits its text. */
    private Rectangle[] cells() {
        FontMetrics metrics = getFontMetrics(getFont());
        int natural = 0;
        int[] widths = new int[labels.size()];
        for (int i = 0; i < labels.size(); i++) {
            widths[i] = metrics.stringWidth(labels.get(i)) + 28;
            natural += widths[i];
        }
        double stretch = Math.max(1.0, (getWidth() - PADDING * 2) / (double) natural);
        Rectangle[] cells = new Rectangle[labels.size()];
        double x = PADDING;
        for (int i = 0; i < labels.size(); i++) {
            double w = widths[i] * stretch;
            cells[i] = new Rectangle((int) Math.round(x), PADDING, (int) Math.round(w), getHeight() - PADDING * 2);
            x += w;
        }
        return cells;
    }

    @Override
    public Dimension getPreferredSize() {
        FontMetrics metrics = getFontMetrics(getFont());
        int width = PADDING * 2;
        for (String label : labels) {
            width += metrics.stringWidth(label) + 28;
        }
        return new Dimension(width, HEIGHT);
    }

    @Override
    public Dimension getMinimumSize() {
        return getPreferredSize();
    }

    @Override
    public Dimension getMaximumSize() {
        return new Dimension(Integer.MAX_VALUE, HEIGHT);
    }

    @Override
    protected void paintComponent(Graphics g) {
        Graphics2D g2 = (Graphics2D) g.create();
        g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        int w = getWidth();
        int h = getHeight();
        g2.setColor(ThemeManager.color(Token.SURFACE));
        g2.fillRoundRect(0, 0, w - 1, h - 1, 10, 10);
        if (isFocusOwner()) {
            g2.setColor(ThemeManager.color(Token.FOCUS_RING));
            g2.setStroke(new java.awt.BasicStroke(2f));
            g2.drawRoundRect(1, 1, w - 3, h - 3, 10, 10);
        }
        Rectangle[] cells = cells();
        g2.setFont(getFont());
        FontMetrics metrics = g2.getFontMetrics();
        for (int i = 0; i < cells.length; i++) {
            Rectangle cell = cells[i];
            if (i == selected) {
                g2.setColor(ThemeManager.card());
                g2.fillRoundRect(cell.x, cell.y, cell.width, cell.height, 8, 8);
                g2.setColor(ThemeManager.color(Token.BORDER_STRONG));
                g2.setStroke(new java.awt.BasicStroke(1f));
                g2.drawRoundRect(cell.x, cell.y, cell.width - 1, cell.height - 1, 8, 8);
            } else if (i == hover) {
                g2.setColor(ThemeManager.color(Token.SURFACE_HOVER));
                g2.fillRoundRect(cell.x, cell.y, cell.width, cell.height, 8, 8);
            }
            g2.setColor(ThemeManager.color(i == selected ? Token.TEXT_PRIMARY : Token.TEXT_SECONDARY));
            String label = labels.get(i);
            int textX = cell.x + (cell.width - metrics.stringWidth(label)) / 2;
            int textY = cell.y + (cell.height + metrics.getAscent()) / 2 - 2;
            g2.drawString(label, textX, textY);
        }
        g2.dispose();
    }
}
