package momentum.tools;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.RenderingHints;
import java.awt.Window;
import java.awt.image.BufferedImage;
import java.nio.file.Path;

import javax.imageio.ImageIO;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JRootPane;
import javax.swing.JScrollPane;
import javax.swing.SwingUtilities;

import momentum.components.PagePanel;
import momentum.util.ThemeManager;

/** Paints a real window of the application into a PNG file. Used by both screenshot tools. */
final class WindowCapture {

    private final Path outputDir;

    WindowCapture(Path outputDir) {
        this.outputDir = outputDir;
    }

    /** Saves the content of a window and returns the file name. */
    String window(Window window, String name) throws Exception {
        return save(name, SwingDriver.onEdt(() -> {
            JRootPane root = SwingUtilities.getRootPane(window.getComponent(0));
            return paint(root, window.getGraphicsConfiguration());
        }));
    }

    /**
     * Saves the whole page body at its full height (a window cannot be taller than the
     * screen, so the page panel is painted on its own, without the sidebar).
     */
    String fullPage(JFrame frame, String name) throws Exception {
        return save(name, SwingDriver.onEdt(() -> {
            JScrollPane scroll = SwingDriver.find(frame, JScrollPane.class,
                    c -> c.isShowing() && c.getViewport().getView() instanceof PagePanel);
            JComponent view = (JComponent) scroll.getViewport().getView();
            view.setSize(view.getWidth(), view.getPreferredSize().height);
            layOut(view);
            BufferedImage image = paint(view, frame.getGraphicsConfiguration());
            view.revalidate();
            return image;
        }));
    }

    /** Renders at the screen's scale factor (e.g. 1.25 or 1.5 on laptops), exactly as Swing paints the window. */
    private static BufferedImage paint(JComponent component, GraphicsConfiguration screen) {
        Dimension size = component.getSize();
        double scale = screen.getDefaultTransform().getScaleX();
        BufferedImage image = new BufferedImage((int) Math.ceil(size.width * scale),
                (int) Math.ceil(size.height * scale), BufferedImage.TYPE_INT_RGB);
        Graphics2D g = image.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.scale(scale, scale);
        g.setColor(ThemeManager.canvas());
        g.fillRect(0, 0, size.width, size.height);
        component.paint(g);
        g.dispose();
        return image;
    }

    private String save(String name, BufferedImage image) throws Exception {
        String file = name + ".png";
        ImageIO.write(image, "png", outputDir.resolve(file).toFile());
        return file;
    }

    private static void layOut(Container container) {
        container.doLayout();
        for (Component child : container.getComponents()) {
            if (child instanceof Container nested) {
                layOut(nested);
            }
        }
    }
}
