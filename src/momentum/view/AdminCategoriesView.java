package momentum.view;

import java.awt.BorderLayout;
import java.util.List;

import javax.swing.JComboBox;
import javax.swing.JPanel;

import com.formdev.flatlaf.FlatClientProperties;

import momentum.components.EmptyStatePanel;
import momentum.components.LineIcon.Glyph;
import momentum.components.PageHeader;
import momentum.components.PagePanel;
import momentum.controller.AdminData;

/**
 * Categories in the Admin Console: choose an account, then manage its categories on the same
 * page the user has ({@link CategoryView}). Every account keeps its own list, so a category
 * never moves to another account.
 */
public class AdminCategoriesView extends JPanel implements Refreshable {

    private static final long serialVersionUID = 1L;

    private final transient AdminData data;
    private final JComboBox<String> ownerBox = new JComboBox<>();
    private CategoryView page;
    private String shownOwner;
    private boolean updating;

    public AdminCategoriesView(AdminData data) {
        super(new BorderLayout());
        this.data = data;
        setOpaque(false);
        ownerBox.putClientProperty(FlatClientProperties.MINIMUM_HEIGHT, 34);
        ownerBox.setPrototypeDisplayValue("long.username.example");
        ownerBox.getAccessibleContext().setAccessibleName("Account");
        ownerBox.addActionListener(e -> {
            if (!updating) {
                showOwner((String) ownerBox.getSelectedItem());
                ownerBox.requestFocusInWindow(); // the box has moved to the header of the new page
            }
        });
    }

    private void showOwner(String owner) {
        if (owner != null && !owner.equals(shownOwner)) {
            removeAll();
            page = new CategoryView(data.categoriesOf(owner), "@" + owner, ownerBox);
            shownOwner = owner;
            add(page, BorderLayout.CENTER);
            revalidate();
            repaint();
        }
        if (page != null) {
            page.refresh();
        }
    }

    private void showNoAccounts() {
        removeAll();
        page = null;
        shownOwner = null;
        PagePanel empty = new PagePanel();
        empty.addSection(new PageHeader("Categories", "Every user account has its own categories"), 0);
        empty.addFillSection(new EmptyStatePanel(Glyph.CATEGORIES, "No user accounts yet",
                "Categories appear here when a user has registered.", null));
        add(empty, BorderLayout.CENTER);
        revalidate();
        repaint();
    }

    @Override
    public void refresh() {
        List<String> owners = data.getOwners();
        updating = true;
        ownerBox.removeAllItems();
        for (String owner : owners) {
            ownerBox.addItem(owner);
        }
        if (owners.contains(shownOwner)) {
            ownerBox.setSelectedItem(shownOwner);
        }
        updating = false;
        if (owners.isEmpty()) {
            showNoAccounts();
        } else {
            showOwner((String) ownerBox.getSelectedItem());
        }
    }
}
