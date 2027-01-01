package momentum.view;

import java.awt.Dimension;
import java.awt.GraphicsEnvironment;
import java.awt.Rectangle;

import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.WindowConstants;

import momentum.components.BrandLogo;

/**
 * The single application window. It shows either the sign-in screen or the main
 * application shell; the navigation controller decides which.
 */
public class MainFrame extends JFrame {

    private static final long serialVersionUID = 1L;
    public static final Dimension MINIMUM_SIZE = new Dimension(1024, 680);

    public MainFrame() {
        super("Momentum");
        setDefaultCloseOperation(WindowConstants.EXIT_ON_CLOSE);
        setIconImages(BrandLogo.appIcons());
        setMinimumSize(MINIMUM_SIZE);

        // up to 1440 x 900 by default, smaller on small screens, centred
        Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
        int width = Math.max(MINIMUM_SIZE.width, Math.min(1440, screen.width - 80));
        int height = Math.max(MINIMUM_SIZE.height, Math.min(900, screen.height - 40));
        setSize(width, height);
        setLocationRelativeTo(null);
    }

    /** Replaces the window content (sign-in screen or application shell). */
    public void showContent(JComponent content) {
        setContentPane(content);
        revalidate();
        repaint();
    }
}
