package momentum.components;

import java.awt.BorderLayout;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.function.Consumer;

import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

import momentum.components.LineIcon.Glyph;
import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Left navigation of the application shell: logo, the main pages, Settings and the
 * signed-in user. Pages are identified by a key (the enum name of NavigationController.Page
 * or AdminNavigationController.Page) so this component stays free of controller code.
 */
public class Sidebar extends JPanel {

    private static final long serialVersionUID = 1L;
    public static final int WIDTH = 232;

    private final Map<String, NavigationButton> buttons = new LinkedHashMap<>();
    private final JPanel top;
    private final JPanel mainItems;
    private final JPanel bottomItems;
    private final Consumer<String> onNavigate;

    public Sidebar(Consumer<String> onNavigate) {
        super(new BorderLayout());
        this.onNavigate = onNavigate;
        setOpaque(true);
        setBackground(ThemeManager.color(Token.SIDEBAR));
        setBorder(BorderFactory.createEmptyBorder(22, 14, 16, 14));

        top = new JPanel();
        top.setOpaque(false);
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        BrandLogo logo = new BrandLogo("logo-full", 22, Token.SIDEBAR_TEXT);
        JPanel logoRow = Ui.transparent(new BorderLayout());
        logoRow.setBorder(BorderFactory.createEmptyBorder(0, 10, 0, 0));
        logoRow.add(logo, BorderLayout.WEST);
        logoRow.setAlignmentX(LEFT_ALIGNMENT);
        logoRow.setMaximumSize(new Dimension(Integer.MAX_VALUE, 26));
        top.add(logoRow);
        top.add(Box.createVerticalStrut(28));

        mainItems = new JPanel();
        mainItems.setOpaque(false);
        mainItems.setLayout(new BoxLayout(mainItems, BoxLayout.Y_AXIS));
        mainItems.setAlignmentX(LEFT_ALIGNMENT);
        top.add(mainItems);

        bottomItems = new JPanel();
        bottomItems.setOpaque(false);
        bottomItems.setLayout(new BoxLayout(bottomItems, BoxLayout.Y_AXIS));

        add(top, BorderLayout.NORTH);
        add(bottomItems, BorderLayout.SOUTH);
    }

    /** Names the workspace under the logo, with a small shield ("Admin Console"). */
    public void setWorkspaceName(String name) {
        JLabel label = Ui.label(name, ThemeManager.semibold(12f), Token.SIDEBAR_MUTED);
        label.setIcon(new LineIcon(Glyph.SHIELD, 14, Token.SIDEBAR_MUTED));
        label.setIconTextGap(6);
        label.setBorder(BorderFactory.createEmptyBorder(10, 10, 0, 0));
        label.setAlignmentX(LEFT_ALIGNMENT);
        top.add(label, 1); // between the logo and the gap above the pages
    }

    /** Adds a page to the main list. */
    public void addPage(String key, String label, Glyph glyph, String shortcut) {
        mainItems.add(createButton(key, label, glyph, shortcut));
        mainItems.add(Box.createVerticalStrut(2));
    }

    /** Adds a page to the bottom group (Settings). */
    public void addBottomPage(String key, String label, Glyph glyph, String shortcut) {
        bottomItems.add(createButton(key, label, glyph, shortcut));
        bottomItems.add(Box.createVerticalStrut(10));
    }

    /** Adds an entry to the bottom group that does something instead of opening a page (Logout). */
    public void addBottomAction(String label, Glyph glyph, Runnable action) {
        NavigationButton button = new NavigationButton(label, glyph, null);
        button.setAlignmentX(LEFT_ALIGNMENT);
        button.addActionListener(e -> action.run());
        bottomItems.add(button);
        bottomItems.add(Box.createVerticalStrut(10));
    }

    /**
     * Signed-in user block with initials, name and a line below it.
     *
     * @param onLogout adds a log-out button when it is not null
     */
    public void setUser(String displayName, String caption, Runnable onLogout) {
        JPanel user = Ui.transparent(new BorderLayout(10, 0));
        user.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(1, 0, 0, 0, ThemeManager.color(Token.SIDEBAR_BORDER)),
                BorderFactory.createEmptyBorder(14, 6, 0, 0)));
        user.add(new Initials(displayName), BorderLayout.WEST);
        JLabel name = Ui.label(displayName, ThemeManager.semibold(13f), Token.SIDEBAR_TEXT);
        JLabel handle = Ui.label(caption, ThemeManager.font(11.5f), Token.SIDEBAR_MUTED);
        user.add(Ui.column(1, name, handle), BorderLayout.CENTER);
        if (onLogout != null) {
            JButton logout = Ui.iconButton(Glyph.LOGOUT, "Log out");
            logout.addActionListener(e -> onLogout.run());
            user.add(logout, BorderLayout.EAST);
        }
        user.setAlignmentX(LEFT_ALIGNMENT);
        bottomItems.add(user);
    }

    public void setSelected(String key) {
        for (Map.Entry<String, NavigationButton> entry : buttons.entrySet()) {
            entry.getValue().setSelectedPage(entry.getKey().equals(key));
        }
    }

    private JComponent createButton(String key, String label, Glyph glyph, String shortcut) {
        NavigationButton button = new NavigationButton(label, glyph, shortcut);
        button.setAlignmentX(LEFT_ALIGNMENT);
        button.addActionListener(e -> onNavigate.accept(key));
        buttons.put(key, button);
        return button;
    }

    @Override
    public Dimension getPreferredSize() {
        return new Dimension(WIDTH, super.getPreferredSize().height);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);
        g.setColor(ThemeManager.color(Token.SIDEBAR_BORDER));
        g.drawLine(getWidth() - 1, 0, getWidth() - 1, getHeight());
    }

    /** Circle with the user's initials. */
    private static final class Initials extends PaintedComponent {
        private static final long serialVersionUID = 1L;
        private final String initials;

        Initials(String name) {
            super(javax.accessibility.AccessibleRole.ICON);
            StringBuilder letters = new StringBuilder();
            for (String part : name.trim().split("\\s+")) {
                if (!part.isEmpty() && letters.length() < 2) {
                    letters.appendCodePoint(Character.toUpperCase(part.codePointAt(0)));
                }
            }
            initials = letters.toString();
            setFont(ThemeManager.semibold(12f));
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(34, 34);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
            int y = (getHeight() - 34) / 2;
            g2.setColor(ThemeManager.color(Token.SIDEBAR_BADGE));
            g2.fillOval(0, y, 34, 34);
            g2.setColor(ThemeManager.color(Token.ON_INK));
            g2.setFont(getFont());
            int textWidth = g2.getFontMetrics().stringWidth(initials);
            g2.drawString(initials, (34 - textWidth) / 2, y + (34 + g2.getFontMetrics().getAscent()) / 2 - 2);
            g2.dispose();
        }
    }
}
