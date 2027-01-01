package momentum.components;

import java.awt.AlphaComposite;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Image;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import javax.imageio.ImageIO;
import javax.accessibility.AccessibleRole;
import javax.swing.JComponent;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Draws the supplied Momentum logo in any theme colour. The PNGs in resources/images
 * are black shapes on a transparent background (made from the original artwork), so
 * the logo can be tinted white on dark surfaces. Scaled copies are cached per size,
 * taking the screen scale into account to stay sharp on high-DPI displays.
 */
public class BrandLogo extends PaintedComponent {

    private static final long serialVersionUID = 1L;
    private static final Map<String, BufferedImage> SOURCES = new HashMap<>();
    private static final Map<String, BufferedImage> CACHE = new HashMap<>();

    private final String resource;
    private final int logicalHeight;
    private final Token colorToken;

    /**
     * @param resource      "logo-full", "logo-mark" or "logo-wordmark"
     * @param logicalHeight height in screen points
     */
    public BrandLogo(String resource, int logicalHeight, Token colorToken) {
        super(AccessibleRole.ICON);
        this.resource = resource;
        this.logicalHeight = logicalHeight;
        this.colorToken = colorToken;
        setOpaque(false);
        getAccessibleContext().setAccessibleName("Momentum");
    }

    @Override
    public Dimension getPreferredSize() {
        BufferedImage source = source(resource);
        if (source == null) {
            return new Dimension(logicalHeight * 4, logicalHeight);
        }
        int width = (int) Math.round(source.getWidth() * (logicalHeight / (double) source.getHeight()));
        return new Dimension(width, logicalHeight);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }

    @Override
    protected void paintComponent(Graphics g) {
        BufferedImage source = source(resource);
        if (source == null) {
            return;
        }
        Graphics2D g2 = (Graphics2D) g.create();
        double deviceScale = g2.getTransform().getScaleX();
        Dimension size = getPreferredSize();
        int deviceWidth = (int) Math.round(size.width * deviceScale);
        int deviceHeight = (int) Math.round(size.height * deviceScale);
        Color color = ThemeManager.color(colorToken);
        BufferedImage image = scaled(source, deviceWidth, deviceHeight, color);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        int y = (getHeight() - size.height) / 2;
        g2.drawImage(image, 0, y, size.width, size.height, null);
        g2.dispose();
    }

    /** Loads (once) one of the logo images, or null if it is missing. */
    public static synchronized BufferedImage source(String resource) {
        if (!SOURCES.containsKey(resource)) {
            BufferedImage image = null;
            try (InputStream in = BrandLogo.class.getResourceAsStream("/images/" + resource + ".png")) {
                if (in != null) {
                    image = ImageIO.read(in);
                }
            } catch (IOException e) {
                System.err.println("Logo " + resource + " could not be read: " + e.getMessage());
            }
            SOURCES.put(resource, image);
        }
        return SOURCES.get(resource);
    }

    /** Window icons in several sizes (the operating system picks the best one). */
    public static List<Image> appIcons() {
        List<Image> icons = new ArrayList<>();
        for (int size : new int[] {16, 20, 24, 32, 40, 48, 64, 128, 256}) {
            BufferedImage icon = source("app-icon-" + size);
            if (icon != null) {
                icons.add(icon);
            }
        }
        return icons;
    }

    private static synchronized BufferedImage scaled(BufferedImage source, int width, int height, Color color) {
        String key = source.hashCode() + ":" + width + "x" + height + ":" + color.getRGB();
        BufferedImage cached = CACHE.get(key);
        if (cached != null) {
            return cached;
        }
        // halve the size step by step for a clean downscale, then finish with bicubic
        BufferedImage current = source;
        int w = source.getWidth();
        int h = source.getHeight();
        while (w / 2 >= width && h / 2 >= height) {
            w /= 2;
            h /= 2;
            current = resize(current, w, h);
        }
        BufferedImage result = resize(current, Math.max(1, width), Math.max(1, height));
        Graphics2D g = result.createGraphics();
        g.setComposite(AlphaComposite.SrcIn); // keep the logo's shape, replace its colour
        g.setColor(color);
        g.fillRect(0, 0, result.getWidth(), result.getHeight());
        g.dispose();
        CACHE.put(key, result);
        return result;
    }

    private static BufferedImage resize(BufferedImage image, int width, int height) {
        BufferedImage out = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = out.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        g.setRenderingHint(RenderingHints.KEY_RENDERING, RenderingHints.VALUE_RENDER_QUALITY);
        g.drawImage(image, 0, 0, width, height, null);
        g.dispose();
        return out;
    }
}
