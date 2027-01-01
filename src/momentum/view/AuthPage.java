package momentum.view;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.GridBagLayout;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;

import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.SwingUtilities;

import momentum.components.Ui;
import momentum.util.ThemeManager;

/**
 * Layout of the sign-in screens: the brand panel on the left and one of several forms on the
 * right. The brand panel is hidden when the window is narrow.
 */
abstract class AuthPage extends JPanel {

    private static final long serialVersionUID = 1L;
    private static final int BRAND_BREAKPOINT = 980;

    private final CardLayout cards = new CardLayout();
    private final JPanel forms = new JPanel(cards);

    protected AuthPage(BrandPanel brand) {
        super(new BorderLayout());
        setBackground(ThemeManager.canvas());
        forms.setOpaque(false);
        add(brand, BorderLayout.WEST);
        add(Ui.scroll(forms), BorderLayout.CENTER);
        addComponentListener(new ComponentAdapter() {
            @Override
            public void componentResized(ComponentEvent e) {
                boolean wide = getWidth() >= BRAND_BREAKPOINT;
                if (brand.isVisible() != wide) {
                    brand.setVisible(wide);
                    revalidate();
                }
            }
        });
    }

    protected void addForm(AuthForm form, String key) {
        JPanel holder = Ui.transparent(new GridBagLayout()); // centres the form
        holder.setBorder(BorderFactory.createEmptyBorder(32, 32, 32, 32));
        holder.add(form);
        forms.add(holder, key);
    }

    protected void showForm(AuthForm form, String key) {
        cards.show(forms, key);
        SwingUtilities.invokeLater(form::focusFirstField);
    }
}
