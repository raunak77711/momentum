package momentum.components;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Component;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.geom.Arc2D;
import java.awt.geom.Area;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.RoundRectangle2D;

import javax.swing.Icon;

import momentum.util.ThemeManager;
import momentum.util.ThemeManager.Token;

/**
 * Original outline icons drawn with Java2D on a 24 x 24 grid, so they stay sharp at any
 * size and screen scaling and need no image files or third-party icon set. The stroke
 * colour is the component's foreground unless a design token is given.
 */
public final class LineIcon implements Icon {

    /** The available pictures. */
    public enum Glyph {
        HOME, DASHBOARD, ACTIVITIES, GOALS, CATEGORIES, SETTINGS, LOGOUT, PLUS, SEARCH, EDIT, TRASH,
        UNDO, SUN, MOON, CALENDAR, CHECK, CHEVRON_LEFT, CHEVRON_RIGHT, CHEVRON_UP, CHEVRON_DOWN,
        ARROW_UP, ARROW_DOWN, ARROW_RIGHT, SORT, CLOSE, CLOCK, FLAG, INFO, ALERT, USER, INBOX,
        CIRCLE, CIRCLE_CHECK, LIST, FILTER, SPARKLE, SHIELD, USERS, LOG, REFRESH, ARCHIVE
    }

    private final Glyph glyph;
    private final int size;
    private final Token colorToken;
    private final float strokeWidth;

    public LineIcon(Glyph glyph, int size) {
        this(glyph, size, null);
    }

    /**
     * @param colorToken design token for the stroke colour, or null to use the foreground
     *                   of the component the icon is painted on
     */
    public LineIcon(Glyph glyph, int size, Token colorToken) {
        this(glyph, size, colorToken, 1.75f);
    }

    public LineIcon(Glyph glyph, int size, Token colorToken, float strokeWidth) {
        this.glyph = glyph;
        this.size = size;
        this.colorToken = colorToken;
        this.strokeWidth = strokeWidth;
    }

    @Override
    public int getIconWidth() {
        return size;
    }

    @Override
    public int getIconHeight() {
        return size;
    }

    @Override
    public void paintIcon(Component c, Graphics g, int x, int y) {
        Graphics2D g2 = (Graphics2D) g.create();
        try {
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
            Color color;
            if (colorToken != null) {
                color = ThemeManager.color(colorToken);
            } else if (c != null && !c.isEnabled()) {
                color = ThemeManager.color(Token.TEXT_TERTIARY);
            } else {
                color = c != null ? c.getForeground() : ThemeManager.textPrimary();
            }
            g2.setColor(color);
            g2.translate(x, y);
            double scale = size / 24.0;
            g2.scale(scale, scale);
            g2.setStroke(new BasicStroke(strokeWidth, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
            draw(g2);
        } finally {
            g2.dispose();
        }
    }

    private void draw(Graphics2D g) {
        switch (glyph) {
            case HOME:
                g.draw(path(3, 10.5, 12, 3, 21, 10.5));
                g.draw(path(5, 9, 5, 20.5, 19, 20.5, 19, 9));
                g.draw(path(10, 20.5, 10, 14.5, 14, 14.5, 14, 20.5));
                break;
            case DASHBOARD:
                g.draw(round(3.5, 3.5, 7, 8, 2));
                g.draw(round(13.5, 3.5, 7, 5, 2));
                g.draw(round(13.5, 11.5, 7, 9, 2));
                g.draw(round(3.5, 14.5, 7, 6, 2));
                break;
            case ACTIVITIES:
                g.draw(path(3.5, 6, 5, 7.5, 8, 4.5));
                g.draw(line(11.5, 6, 20.5, 6));
                g.draw(path(3.5, 12.5, 5, 14, 8, 11));
                g.draw(line(11.5, 12.5, 20.5, 12.5));
                g.draw(round(3.75, 17.25, 3.75, 3.75, 1.2));
                g.draw(line(11.5, 19, 20.5, 19));
                break;
            case GOALS:
                g.draw(circle(12, 12, 9));
                g.draw(circle(12, 12, 5.5));
                g.fill(circle(12, 12, 1.6));
                break;
            case CATEGORIES:
                g.draw(closed(3.5, 3.5, 11.5, 3.5, 20.5, 12.5, 12.5, 20.5, 3.5, 11.5));
                g.fill(circle(8, 8, 1.4));
                break;
            case SETTINGS:
                g.draw(line(4, 6.5, 7, 6.5));
                g.draw(line(11, 6.5, 20, 6.5));
                g.draw(circle(9, 6.5, 2));
                g.draw(line(4, 12, 13, 12));
                g.draw(line(17, 12, 20, 12));
                g.draw(circle(15, 12, 2));
                g.draw(line(4, 17.5, 6, 17.5));
                g.draw(line(10, 17.5, 20, 17.5));
                g.draw(circle(8, 17.5, 2));
                break;
            case LOGOUT:
                g.draw(path(9.5, 20.5, 5.5, 20.5, 3.5, 18.5, 3.5, 5.5, 5.5, 3.5, 9.5, 3.5));
                g.draw(path(15.5, 7.5, 20, 12, 15.5, 16.5));
                g.draw(line(20, 12, 9, 12));
                break;
            case PLUS:
                g.draw(line(12, 5, 12, 19));
                g.draw(line(5, 12, 19, 12));
                break;
            case SEARCH:
                g.draw(circle(11, 11, 6.5));
                g.draw(line(15.8, 15.8, 20.5, 20.5));
                break;
            case EDIT:
                g.draw(closed(16, 3.75, 20.25, 8, 8.5, 19.75, 3.75, 20.25, 4.25, 15.5));
                g.draw(line(13.5, 6.25, 17.75, 10.5));
                break;
            case TRASH:
                g.draw(line(3.5, 6.5, 20.5, 6.5));
                g.draw(path(9, 6.5, 9, 4, 15, 4, 15, 6.5));
                g.draw(path(5.5, 6.5, 6.5, 20.5, 17.5, 20.5, 18.5, 6.5));
                g.draw(line(10, 11, 10, 16.5));
                g.draw(line(14, 11, 14, 16.5));
                break;
            case UNDO: {
                g.draw(path(8.5, 14, 4, 9.5, 8.5, 5));
                Path2D curve = new Path2D.Double();
                curve.moveTo(4, 9.5);
                curve.lineTo(14.5, 9.5);
                curve.append(new Arc2D.Double(9.5, 9.5, 10, 10, 90, -180, Arc2D.OPEN), true);
                curve.lineTo(10.5, 19.5);
                g.draw(curve);
                break;
            }
            case SUN:
                g.draw(circle(12, 12, 4));
                for (int i = 0; i < 8; i++) {
                    double angle = Math.toRadians(i * 45);
                    g.draw(line(12 + Math.cos(angle) * 7, 12 + Math.sin(angle) * 7,
                            12 + Math.cos(angle) * 9.5, 12 + Math.sin(angle) * 9.5));
                }
                break;
            case MOON: {
                Area moon = new Area(circle(12, 12, 8.5));
                moon.subtract(new Area(circle(17, 7.5, 7)));
                g.draw(moon);
                break;
            }
            case CALENDAR:
                g.draw(round(3.5, 5, 17, 15.5, 2.5));
                g.draw(line(3.5, 10, 20.5, 10));
                g.draw(line(8, 3, 8, 7));
                g.draw(line(16, 3, 16, 7));
                break;
            case CHECK:
                g.draw(path(5, 12.5, 10, 17.5, 19.5, 7));
                break;
            case CHEVRON_LEFT:
                g.draw(path(15, 18, 9, 12, 15, 6));
                break;
            case CHEVRON_RIGHT:
                g.draw(path(9, 6, 15, 12, 9, 18));
                break;
            case CHEVRON_UP:
                g.draw(path(6, 15, 12, 9, 18, 15));
                break;
            case CHEVRON_DOWN:
                g.draw(path(6, 9, 12, 15, 18, 9));
                break;
            case ARROW_UP:
                g.draw(line(12, 19, 12, 5));
                g.draw(path(6, 11, 12, 5, 18, 11));
                break;
            case ARROW_DOWN:
                g.draw(line(12, 5, 12, 19));
                g.draw(path(6, 13, 12, 19, 18, 13));
                break;
            case ARROW_RIGHT:
                g.draw(line(5, 12, 19, 12));
                g.draw(path(13, 6, 19, 12, 13, 18));
                break;
            case SORT:
                g.draw(line(7.5, 4.5, 7.5, 19.5));
                g.draw(path(4, 8, 7.5, 4.5, 11, 8));
                g.draw(line(16.5, 19.5, 16.5, 4.5));
                g.draw(path(13, 16, 16.5, 19.5, 20, 16));
                break;
            case CLOSE:
                g.draw(line(6, 6, 18, 18));
                g.draw(line(18, 6, 6, 18));
                break;
            case CLOCK:
                g.draw(circle(12, 12, 8.75));
                g.draw(path(12, 7, 12, 12, 15.5, 14));
                break;
            case FLAG:
                g.draw(line(5, 21, 5, 3.5));
                g.draw(closed(5, 4, 18.5, 4, 15.5, 8.75, 18.5, 13.5, 5, 13.5));
                break;
            case INFO:
                g.draw(circle(12, 12, 8.75));
                g.draw(line(12, 11, 12, 16.5));
                g.fill(circle(12, 7.75, 1.1));
                break;
            case ALERT:
                g.draw(closed(12, 3.75, 21, 19.75, 3, 19.75));
                g.draw(line(12, 9.5, 12, 14));
                g.fill(circle(12, 16.9, 1.1));
                break;
            case USER:
                g.draw(circle(12, 8, 4));
                g.draw(new Arc2D.Double(4.5, 13.5, 15, 14, 0, 180, Arc2D.OPEN));
                break;
            case INBOX:
                g.draw(closed(3.5, 13, 6.5, 5, 17.5, 5, 20.5, 13, 20.5, 19, 3.5, 19));
                g.draw(path(3.5, 13, 8.5, 13, 10, 15.5, 14, 15.5, 15.5, 13, 20.5, 13));
                break;
            case CIRCLE:
                g.draw(circle(12, 12, 8));
                break;
            case CIRCLE_CHECK:
                g.draw(circle(12, 12, 8.75));
                g.draw(path(8, 12.25, 11, 15.25, 16.25, 9.25));
                break;
            case LIST:
                g.draw(line(9, 6.5, 20.5, 6.5));
                g.draw(line(9, 12, 20.5, 12));
                g.draw(line(9, 17.5, 20.5, 17.5));
                g.fill(circle(4.5, 6.5, 1.2));
                g.fill(circle(4.5, 12, 1.2));
                g.fill(circle(4.5, 17.5, 1.2));
                break;
            case FILTER:
                g.draw(closed(3.5, 4.5, 20.5, 4.5, 14, 12.5, 14, 19, 10, 20.5, 10, 12.5));
                break;
            case SHIELD: {
                Path2D shield = new Path2D.Double();
                shield.moveTo(12, 3);
                shield.lineTo(19.5, 5.75);
                shield.lineTo(19.5, 11.5);
                shield.curveTo(19.5, 16.25, 16.5, 19.5, 12, 21);
                shield.curveTo(7.5, 19.5, 4.5, 16.25, 4.5, 11.5);
                shield.lineTo(4.5, 5.75);
                shield.closePath();
                g.draw(shield);
                g.draw(path(8.75, 12, 11, 14.25, 15.25, 9.75));
                break;
            }
            case USERS:
                g.draw(circle(9, 8, 3.75));
                g.draw(new Arc2D.Double(2.5, 13.75, 13, 13, 0, 180, Arc2D.OPEN));
                g.draw(new Arc2D.Double(12.5, 4.25, 7.5, 7.5, -90, 180, Arc2D.OPEN));
                g.draw(new Arc2D.Double(11.5, 14, 10, 13, 0, 75, Arc2D.OPEN));
                break;
            case LOG:
                g.draw(round(4.5, 3.5, 15, 17, 2.5));
                g.draw(line(8.5, 8.5, 15.5, 8.5));
                g.draw(line(8.5, 12, 15.5, 12));
                g.draw(line(8.5, 15.5, 12.5, 15.5));
                break;
            case REFRESH:
                g.draw(new Arc2D.Double(4, 4, 16, 16, 20, 290, Arc2D.OPEN));
                g.draw(path(20, 3.75, 20, 9.25, 14.5, 9.25));
                break;
            case ARCHIVE:
                g.draw(round(3.5, 4, 17, 4.5, 1.2));
                g.draw(path(5, 8.5, 5, 20, 19, 20, 19, 8.5));
                g.draw(line(10, 12.5, 14, 12.5));
                break;
            case SPARKLE:
            default:
                g.draw(closed(12, 3.5, 13.8, 10.2, 20.5, 12, 13.8, 13.8, 12, 20.5, 10.2, 13.8, 3.5, 12, 10.2, 10.2));
                break;
        }
    }

    // ---------------------------------------------------------------- shape helpers

    private static Shape line(double x1, double y1, double x2, double y2) {
        return new Line2D.Double(x1, y1, x2, y2);
    }

    private static Shape circle(double cx, double cy, double r) {
        return new Ellipse2D.Double(cx - r, cy - r, r * 2, r * 2);
    }

    private static Shape round(double x, double y, double w, double h, double arc) {
        return new RoundRectangle2D.Double(x, y, w, h, arc * 2, arc * 2);
    }

    /** Open polyline through the given x,y pairs. */
    private static Path2D path(double... points) {
        Path2D path = new Path2D.Double();
        path.moveTo(points[0], points[1]);
        for (int i = 2; i < points.length; i += 2) {
            path.lineTo(points[i], points[i + 1]);
        }
        return path;
    }

    /** Closed polygon through the given x,y pairs. */
    private static Path2D closed(double... points) {
        Path2D path = path(points);
        path.closePath();
        return path;
    }
}
