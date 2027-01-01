package momentum.components;

import java.awt.FontMetrics;
import java.awt.Graphics2D;

/**
 * Draws numbers with tabular (equal-width) digits. Java2D cannot switch on the font's
 * own tabular-figures feature, and Inter's default digits are proportional (a "1" is
 * narrower than a "0"). Columns of numbers would then not line up, so each digit is
 * centred in a cell as wide as the widest digit.
 */
public final class TabularNumbers {

    private TabularNumbers() {
    }

    /** Width of the widest digit for this font. */
    public static int digitWidth(FontMetrics metrics) {
        int widest = 0;
        for (char c = '0'; c <= '9'; c++) {
            widest = Math.max(widest, metrics.charWidth(c));
        }
        return widest;
    }

    /** Width the text takes when drawn with {@link #draw}. */
    public static int stringWidth(FontMetrics metrics, String text) {
        int cell = digitWidth(metrics);
        int width = 0;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            width += Character.isDigit(c) ? cell : metrics.charWidth(c);
        }
        return width;
    }

    /** Draws text with its baseline at y, digits in fixed-width cells. */
    public static void draw(Graphics2D g, String text, float x, float y) {
        FontMetrics metrics = g.getFontMetrics();
        int cell = digitWidth(metrics);
        float cursor = x;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            String s = String.valueOf(c);
            if (Character.isDigit(c)) {
                g.drawString(s, cursor + (cell - metrics.charWidth(c)) / 2f, y);
                cursor += cell;
            } else {
                g.drawString(s, cursor, y);
                cursor += metrics.charWidth(c);
            }
        }
    }
}
