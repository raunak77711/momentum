package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;

import javax.swing.JComponent;
import javax.swing.JPanel;

import momentum.components.Sidebar;
import momentum.util.ThemeManager;

/**
 * Layout of the signed-in application: the sidebar on the left and the current page
 * on the right (pages are swapped with a CardLayout, so each keeps its state).
 */
public class AppShell extends JPanel {

    private static final long serialVersionUID = 1L;

    private final Sidebar sidebar;
    private final CardLayout cards = new CardLayout();
    private final JPanel pages = new JPanel(cards);

    public AppShell(Sidebar sidebar) {
        super(new BorderLayout());
        this.sidebar = sidebar;
        setBackground(ThemeManager.canvas());
        pages.setBackground(ThemeManager.canvas());
        add(sidebar, BorderLayout.WEST);
        add(pages, BorderLayout.CENTER);
    }

    public Sidebar getSidebar() {
        return sidebar;
    }

    public void addPage(String key, JComponent page) {
        pages.add(page, key);
    }

    public void showPage(String key) {
        cards.show(pages, key);
        sidebar.setSelected(key);
    }
}
