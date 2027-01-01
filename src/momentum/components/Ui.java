package momentum.components;

import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JPasswordField;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.text.DefaultCaret;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Factory methods for the standard text styles, buttons and inputs, so every screen
 * uses the same typography and controls instead of styling components one by one.
 */
public final class Ui {

    /** Standard spacing steps (px). */
    public static final int GAP_XS = 4;
    public static final int GAP_S = 8;
    public static final int GAP_M = 12;
    public static final int GAP_L = 16;
    public static final int GAP_XL = 24;
    public static final int PAGE_PADDING = 32;

    private Ui() {
    }

    // ================================================================ text

    /** Page title, 24px semibold. */
    public static JLabel pageTitle(String text) {
        return label(text, ThemeManager.semibold(24f), Token.TEXT_PRIMARY);
    }

    /** Card or section heading, 15px semibold. */
    public static JLabel heading(String text) {
        return label(text, ThemeManager.semibold(15f), Token.TEXT_PRIMARY);
    }

    /** Small heading, 13px semibold. */
    public static JLabel subheading(String text) {
        return label(text, ThemeManager.semibold(13f), Token.TEXT_PRIMARY);
    }

    public static JLabel body(String text) {
        return label(text, ThemeManager.font(13f), Token.TEXT_PRIMARY);
    }

    /** Secondary information, 12.5px grey. */
    public static JLabel muted(String text) {
        return label(text, ThemeManager.font(12.5f), Token.TEXT_SECONDARY);
    }

    /** Captions and table hints, 11.5px light grey. */
    public static JLabel caption(String text) {
        return label(text, ThemeManager.font(11.5f), Token.TEXT_SECONDARY);
    }

    public static JLabel label(String text, Font font, Token color) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(ThemeManager.color(color));
        return label;
    }

    /** Read-only text that wraps across lines (for messages and descriptions). */
    public static JTextArea paragraph(String text, float size, Token color) {
        // Created empty: new JTextArea(text) calls select(0, 0), which later scrolls the page to
        // this paragraph's caret even when it is far down a page that is not showing yet.
        JTextArea area = new JTextArea();
        // read-only text must not scroll the page to its caret when its text is set or changed
        ((DefaultCaret) area.getCaret()).setUpdatePolicy(DefaultCaret.NEVER_UPDATE);
        area.setText(text);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setEditable(false);
        area.setFocusable(false);
        area.setOpaque(false);
        area.setBorder(BorderFactory.createEmptyBorder());
        area.setFont(ThemeManager.font(size));
        area.setForeground(ThemeManager.color(color));
        area.putClientProperty(FlatClientProperties.STYLE, "margin: 0,0,0,0");
        return area;
    }

    // ================================================================ buttons

    /** Main call to action: dark fill (light fill in dark mode). */
    public static JButton primaryButton(String text, Glyph glyph) {
        JButton button = button(text, glyph, Token.ON_INK);
        button.putClientProperty(FlatClientProperties.STYLE_CLASS, "primary");
        return button;
    }

    /** Neutral outlined button. */
    public static JButton secondaryButton(String text, Glyph glyph) {
        JButton button = button(text, glyph, null);
        button.putClientProperty(FlatClientProperties.STYLE_CLASS, "secondary");
        return button;
    }

    /** Red outlined button for destructive actions. */
    public static JButton dangerButton(String text, Glyph glyph) {
        JButton button = button(text, glyph, Token.DANGER_TEXT);
        button.putClientProperty(FlatClientProperties.STYLE_CLASS, "danger");
        return button;
    }

    /** Text-only button that looks like a link. */
    public static JButton linkButton(String text) {
        JButton button = new JButton(text);
        button.putClientProperty(FlatClientProperties.STYLE_CLASS, "link");
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setFocusPainted(true);
        return button;
    }

    /** Square, borderless icon button with a tooltip (the tooltip doubles as its accessible name). */
    public static JButton iconButton(Glyph glyph, String tooltip) {
        JButton button = new JButton(new LineIcon(glyph, 18));
        button.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        button.setToolTipText(tooltip);
        button.getAccessibleContext().setAccessibleName(tooltip);
        button.setForeground(ThemeManager.textSecondary());
        button.setFocusable(true);
        button.setPreferredSize(new Dimension(34, 34));
        return button;
    }

    private static JButton button(String text, Glyph glyph, Token iconColor) {
        JButton button = new JButton(text);
        if (glyph != null) {
            button.setIcon(new LineIcon(glyph, 16, iconColor, 2f));
            button.setIconTextGap(6);
        }
        button.setFont(ThemeManager.semibold(13f));
        button.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 34);
        return button;
    }

    // ================================================================ inputs

    public static JTextField textField(String placeholder) {
        JTextField field = new JTextField();
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        field.setFont(ThemeManager.font(13f));
        return field;
    }

    /** Password input with FlatLaf's built-in show/hide (reveal) button. */
    public static JPasswordField passwordField(String placeholder) {
        JPasswordField field = new JPasswordField();
        field.putClientProperty(FlatClientProperties.PLACEHOLDER_TEXT, placeholder);
        field.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 38);
        field.putClientProperty(FlatClientProperties.STYLE, "showRevealButton: true");
        field.setFont(ThemeManager.font(13f));
        return field;
    }

    public static JTextArea textArea(int rows) {
        JTextArea area = new JTextArea(rows, 20);
        area.setLineWrap(true);
        area.setWrapStyleWord(true);
        area.setFont(ThemeManager.font(13f));
        return area;
    }

    /** Puts a text area into a scroll pane that looks like a regular text field. */
    public static JScrollPane textAreaScroll(JTextArea area) {
        JScrollPane scroll = new JScrollPane(area);
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        return scroll;
    }

    // ================================================================ layout helpers

    /** Transparent panel with a horizontal FlowLayout. */
    public static JPanel row(int align, int gap, Component... children) {
        JPanel panel = new JPanel(new FlowLayout(align, gap, 0));
        panel.setOpaque(false);
        for (Component child : children) {
            panel.add(child);
        }
        return panel;
    }

    /** Transparent panel stacking its children vertically, left-aligned. */
    public static JPanel column(int gap, JComponent... children) {
        JPanel panel = new JPanel();
        panel.setLayout(new BoxLayout(panel, BoxLayout.Y_AXIS));
        panel.setOpaque(false);
        for (int i = 0; i < children.length; i++) {
            children[i].setAlignmentX(Component.LEFT_ALIGNMENT);
            panel.add(children[i]);
            if (i < children.length - 1 && gap > 0) {
                panel.add(Box.createVerticalStrut(gap));
            }
        }
        return panel;
    }

    /** Places a component at the left, vertically centred in the space it is given. */
    public static JPanel leftCentered(JComponent component) {
        JPanel panel = transparent(new java.awt.GridBagLayout());
        java.awt.GridBagConstraints c = new java.awt.GridBagConstraints();
        c.anchor = java.awt.GridBagConstraints.WEST;
        c.weightx = 1;
        c.weighty = 1;
        panel.add(component, c);
        return panel;
    }

    /** Keeps a component at the top of the space it is given instead of stretching it. */
    public static JPanel top(JComponent component) {
        JPanel panel = transparent(new java.awt.BorderLayout());
        panel.add(component, java.awt.BorderLayout.NORTH);
        return panel;
    }

    public static JPanel transparent(java.awt.LayoutManager layout) {
        JPanel panel = new JPanel(layout);
        panel.setOpaque(false);
        return panel;
    }

    /** Vertical scroll pane without a border, with comfortable wheel speed. */
    public static JScrollPane scroll(JComponent content) {
        JScrollPane scroll = new JScrollPane(content);
        scroll.setBorder(BorderFactory.createEmptyBorder());
        scroll.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scroll.getVerticalScrollBar().setUnitIncrement(18);
        scroll.getViewport().setOpaque(false);
        scroll.setOpaque(false);
        return scroll;
    }

    /** A small pill such as "Sample", drawn as text with a rounded outline. */
    public static JLabel tag(String text) {
        JLabel tag = new JLabel(text) {
            private static final long serialVersionUID = 1L;

            @Override
            protected void paintComponent(java.awt.Graphics g) {
                java.awt.Graphics2D g2 = (java.awt.Graphics2D) g.create();
                g2.setRenderingHint(java.awt.RenderingHints.KEY_ANTIALIASING, java.awt.RenderingHints.VALUE_ANTIALIAS_ON);
                g2.setColor(ThemeManager.surface());
                g2.fillRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.setColor(ThemeManager.border());
                g2.drawRoundRect(0, 0, getWidth() - 1, getHeight() - 1, getHeight(), getHeight());
                g2.dispose();
                super.paintComponent(g);
            }
        };
        tag.setFont(ThemeManager.semibold(10.5f));
        tag.setForeground(ThemeManager.textSecondary());
        tag.setHorizontalAlignment(SwingConstants.CENTER);
        tag.setBorder(BorderFactory.createEmptyBorder(1, 7, 1, 7));
        return tag;
    }

    /** Text colour for a token, as a convenience for renderers. */
    public static Color color(Token token) {
        return ThemeManager.color(token);
    }

    /** Leading icon inside a text field (e.g. a magnifier in the search box). */
    public static void setLeadingIcon(JTextField field, Glyph glyph) {
        Icon icon = new LineIcon(glyph, 16, Token.TEXT_SECONDARY);
        field.putClientProperty(FlatClientProperties.TEXT_FIELD_LEADING_ICON, icon);
    }
}
