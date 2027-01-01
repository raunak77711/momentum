package momentum.components;

import java.awt.BorderLayout;
import java.awt.FlowLayout;

import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/**
 * Top of every page: title and subtitle on the left, the page's main actions on the right.
 */
public class PageHeader extends JPanel {

    private static final long serialVersionUID = 1L;

    private final JLabel title;
    private final JLabel subtitle;
    private final JPanel actions;

    public PageHeader(String titleText, String subtitleText) {
        super(new BorderLayout(Ui.GAP_L, 0));
        setOpaque(false);
        setBorder(BorderFactory.createEmptyBorder(0, 0, Ui.GAP_XL, 0));
        title = Ui.pageTitle(titleText);
        subtitle = Ui.muted(subtitleText);
        add(Ui.column(4, title, subtitle), BorderLayout.CENTER);
        actions = new JPanel(new FlowLayout(FlowLayout.RIGHT, Ui.GAP_S, 0));
        actions.setOpaque(false);
        add(actions, BorderLayout.EAST);
    }

    public void addAction(JComponent action) {
        actions.add(action);
    }

    public void setTitle(String text) {
        title.setText(text);
    }

    public void setSubtitle(String text) {
        subtitle.setText(text);
        subtitle.setToolTipText(text); // the full text stays readable if a narrow window shortens it
    }
}
