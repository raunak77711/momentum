package momentum.components;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Insets;
import java.awt.LayoutManager;
import java.util.ArrayList;
import java.util.List;

import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.LineIcon.Glyph;

/**
 * A row of equally wide cards. It shows as many cards as fit in the available width and
 * pages through the rest with the previous and next buttons, one card per click (no
 * animation). The Home screen uses it for the "Recently added" queue.
 *
 * <p>The buttons and the position label ("1-3 of 5") are returned by {@link #getControls()}
 * so the caller can place them in a card header.
 */
public class Carousel extends JPanel {

    private static final long serialVersionUID = 1L;

    private final int minCardWidth;
    private final int gap;
    private final List<JComponent> cards = new ArrayList<>();
    private final JButton previous = Ui.iconButton(Glyph.CHEVRON_LEFT, "Previous");
    private final JButton next = Ui.iconButton(Glyph.CHEVRON_RIGHT, "Next");
    private final JLabel position = Ui.caption("");
    private final JPanel controls;
    private int first;            // index of the first card on screen
    private int visibleCount = 1; // how many cards fit; worked out on every layout

    /**
     * @param minCardWidth the narrowest a card may become before one fewer card is shown
     * @param gap          space between cards in pixels
     */
    public Carousel(int minCardWidth, int gap) {
        this.minCardWidth = minCardWidth;
        this.gap = gap;
        setOpaque(false);
        setLayout(new StripLayout());
        previous.addActionListener(e -> scrollBy(-1));
        next.addActionListener(e -> scrollBy(1));
        controls = Ui.row(FlowLayout.RIGHT, 2, position, previous, next);
        getAccessibleContext().setAccessibleName("Carousel");
    }

    /** Previous / next buttons and the position label, for the caller's header. */
    public JComponent getControls() {
        return controls;
    }

    /** Replaces the cards and goes back to the first one. */
    public void setCards(List<? extends JComponent> newCards) {
        removeAll();
        cards.clear();
        cards.addAll(newCards);
        for (JComponent card : cards) {
            add(card);
        }
        first = 0;
        updateControls();
        revalidate();
        repaint();
    }

    private void scrollBy(int step) {
        int last = Math.max(0, cards.size() - visibleCount);
        first = Math.max(0, Math.min(last, first + step));
        updateControls();
        revalidate();
        repaint();
    }

    private void updateControls() {
        boolean paging = cards.size() > visibleCount;
        previous.setVisible(paging);
        next.setVisible(paging);
        previous.setEnabled(first > 0);
        next.setEnabled(first + visibleCount < cards.size());
        String text = !paging ? "" : (first + 1) + "\u2013" + Math.min(cards.size(), first + visibleCount)
                + " of " + cards.size();
        if (!text.equals(position.getText())) {
            position.setText(text);
        }
        position.setVisible(paging);
        getAccessibleContext().setAccessibleDescription(paging ? "Showing " + text : null);
    }

    /**
     * Lays the visible cards out side by side with equal widths and hides the others.
     * How many are visible depends on the width: as many as can each be at least minCardWidth wide.
     */
    private final class StripLayout implements LayoutManager {

        @Override
        public void layoutContainer(Container parent) {
            Insets insets = parent.getInsets();
            int width = parent.getWidth() - insets.left - insets.right;
            int height = parent.getHeight() - insets.top - insets.bottom;
            int fit = Math.max(1, (width + gap) / (minCardWidth + gap));
            int count = Math.max(1, Math.min(fit, cards.size()));
            int lastFirst = Math.max(0, cards.size() - count);
            boolean changed = count != visibleCount || first > lastFirst;
            visibleCount = count;
            first = Math.min(first, lastFirst);

            int cardWidth = (width - gap * (count - 1)) / count;
            int x = insets.left;
            for (int i = 0; i < cards.size(); i++) {
                JComponent card = cards.get(i);
                boolean shown = i >= first && i < first + count;
                if (card.isVisible() != shown) {
                    card.setVisible(shown);
                }
                if (shown) {
                    card.setBounds(x, insets.top, cardWidth, height);
                    x += cardWidth + gap;
                }
            }
            if (changed) {
                updateControls();
            }
        }

        @Override
        public Dimension preferredLayoutSize(Container parent) {
            Insets insets = parent.getInsets();
            int height = 0;
            for (Component card : cards) {
                height = Math.max(height, card.getPreferredSize().height);
            }
            // only one card's width is requested, so the carousel never makes the page wider
            return new Dimension(minCardWidth + insets.left + insets.right, height + insets.top + insets.bottom);
        }

        @Override
        public Dimension minimumLayoutSize(Container parent) {
            return preferredLayoutSize(parent);
        }

        @Override
        public void addLayoutComponent(String name, Component comp) {
            // the cards are tracked in the cards list
        }

        @Override
        public void removeLayoutComponent(Component comp) {
            // the cards are tracked in the cards list
        }
    }
}
