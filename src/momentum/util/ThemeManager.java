package momentum.util;

import java.awt.Color;
import java.awt.Font;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Properties;

import javax.swing.UIManager;
import javax.swing.plaf.FontUIResource;

import com.formdev.flatlaf.FlatLaf;
import com.formdev.flatlaf.FlatLightLaf;
import com.formdev.flatlaf.FlatPropertiesLaf;
import com.formdev.flatlaf.fonts.inter.FlatInterFont;

/**
 * Installs the Momentum look and feel (FlatLaf + bundled Inter font) and gives the custom
 * components access to the design tokens defined in resources/themes/*.properties.
 * Colours are always read from here, never hard-coded in views, so switching between the
 * light and dark theme changes the whole interface consistently.
 * <p>
 * The Admin Console uses the same themes with a second, smaller file on top that replaces
 * only the colours ({@link Palette#ADMIN}), so both workspaces share fonts, shapes and sizes.
 */
public final class ThemeManager {

    /** Named colours of the design system (keys in the theme properties files). */
    public enum Token {
        TEXT_PRIMARY("Momentum.textPrimary"),
        TEXT_SECONDARY("Momentum.textSecondary"),
        TEXT_TERTIARY("Momentum.textTertiary"),
        BORDER("Momentum.border"),
        BORDER_STRONG("Momentum.borderStrong"),
        SURFACE("Momentum.surface"),
        SURFACE_HOVER("Momentum.surfaceHover"),
        CANVAS("Momentum.canvas"),
        CARD("Momentum.card"),
        SIDEBAR("Momentum.sidebar"),
        SIDEBAR_TEXT("Momentum.sidebarText"),
        SIDEBAR_MUTED("Momentum.sidebarMuted"),
        SIDEBAR_SELECTED("Momentum.sidebarSelected"),
        SIDEBAR_SELECTED_BORDER("Momentum.sidebarSelectedBorder"),
        SIDEBAR_HOVER("Momentum.sidebarHover"),
        SIDEBAR_BORDER("Momentum.sidebarBorder"),
        SIDEBAR_BADGE("Momentum.sidebarBadge"),
        SIDEBAR_FOCUS("Momentum.sidebarFocus"),
        INK("Momentum.ink"),
        INK_HOVER("Momentum.inkHover"),
        ON_INK("Momentum.onInk"),
        BRAND_PANEL("Momentum.brandPanel"),
        BRAND_TEXT("Momentum.brandText"),
        BRAND_MUTED("Momentum.brandMuted"),
        BRAND_LINE("Momentum.brandLine"),
        SUCCESS("Momentum.success"),
        SUCCESS_TEXT("Momentum.successText"),
        SUCCESS_SOFT("Momentum.successSoft"),
        WARNING("Momentum.warning"),
        WARNING_TEXT("Momentum.warningText"),
        WARNING_SOFT("Momentum.warningSoft"),
        DANGER("Momentum.danger"),
        DANGER_TEXT("Momentum.dangerText"),
        DANGER_SOFT("Momentum.dangerSoft"),
        NEUTRAL_STATUS("Momentum.neutralStatus"),
        CHART_MUTED("Momentum.chartMuted"),
        CHART_EMPHASIS("Momentum.chartEmphasis"),
        GRIDLINE("Momentum.gridline"),
        CHART_SERIES_1("Momentum.chartSeries1"),
        CHART_SERIES_2("Momentum.chartSeries2"),
        CHART_SERIES_3("Momentum.chartSeries3"),
        CHART_SERIES_4("Momentum.chartSeries4"),
        CHART_SERIES_5("Momentum.chartSeries5"),
        HEATMAP_EMPTY("Momentum.heatmap0"),
        HEATMAP_1("Momentum.heatmap1"),
        HEATMAP_2("Momentum.heatmap2"),
        HEATMAP_3("Momentum.heatmap3"),
        HEATMAP_4("Momentum.heatmap4"),
        FOCUS_RING("Momentum.focusRing"),
        LABEL_ON_WARNING("Momentum.labelOnWarning"),
        LABEL_ON_FILL("Momentum.labelOnFill");

        private final String key;

        Token(String key) {
            this.key = key;
        }

        public String getKey() {
            return key;
        }
    }

    /** The colours of the two workspaces. */
    public enum Palette {
        USER, ADMIN
    }

    public static final String FONT_FAMILY = FlatInterFont.FAMILY;
    public static final String FONT_FAMILY_SEMIBOLD = FlatInterFont.FAMILY_SEMIBOLD;
    public static final int BASE_FONT_SIZE = 13;

    private static boolean dark;
    private static Palette palette = Palette.USER;
    private static boolean fontsInstalled;

    private ThemeManager() {
    }

    /**
     * Sets up the look and feel. Must be called on the Event Dispatch Thread before
     * any window is created.
     */
    public static void install(boolean darkTheme) {
        if (!fontsInstalled) {
            FlatInterFont.install();
            FlatLaf.setPreferredFontFamily(FlatInterFont.FAMILY);
            FlatLaf.setPreferredLightFontFamily(FlatInterFont.FAMILY_LIGHT);
            FlatLaf.setPreferredSemiboldFontFamily(FlatInterFont.FAMILY_SEMIBOLD);
            fontsInstalled = true;
        }
        apply(darkTheme);
    }

    /** Switches theme and asks every open window to repaint with the new defaults. */
    public static void switchTheme(boolean darkTheme) {
        apply(darkTheme);
        FlatLaf.updateUI();
    }

    /** Switches to the colours of the user workspace or the Admin Console; keeps light or dark. */
    public static void switchPalette(Palette newPalette) {
        if (newPalette != palette) {
            palette = newPalette;
            switchTheme(dark);
        }
    }

    public static boolean isDark() {
        return dark;
    }

    private static void apply(boolean darkTheme) {
        Properties properties = new Properties();
        try {
            load(properties, darkTheme ? "MomentumDark" : "MomentumLight");
            if (palette == Palette.ADMIN) {
                load(properties, darkTheme ? "MomentumAdminDark" : "MomentumAdminLight");
            }
            FlatLaf.setup(new FlatPropertiesLaf(darkTheme ? "Momentum Dark" : "Momentum Light", properties));
        } catch (IOException e) {
            // the app still works with the plain FlatLaf light theme if the theme file is missing
            System.err.println("Momentum theme could not be loaded: " + e.getMessage());
            FlatLightLaf.setup();
        }
        UIManager.put("defaultFont", new FontUIResource(FONT_FAMILY, Font.PLAIN, BASE_FONT_SIZE));
        dark = darkTheme;
    }

    /** Adds the keys of a theme file; a key that is already there gets the new value. */
    private static void load(Properties properties, String name) throws IOException {
        try (InputStream in = ThemeManager.class.getResourceAsStream("/themes/" + name + ".properties")) {
            if (in == null) {
                throw new IOException("Theme file " + name + ".properties is missing from the classpath.");
            }
            try (Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
                properties.load(reader);
            }
        }
    }

    // ================================================================ tokens

    public static Color color(Token token) {
        Color color = UIManager.getColor(token.getKey());
        return color != null ? color : Color.GRAY;
    }

    /** Heatmap shade for a level from 0 (nothing completed) to 4 (busiest day). */
    public static Color heatmapLevel(int level) {
        Token[] shades = {Token.HEATMAP_EMPTY, Token.HEATMAP_1, Token.HEATMAP_2, Token.HEATMAP_3, Token.HEATMAP_4};
        return color(shades[Math.max(0, Math.min(shades.length - 1, level))]);
    }

    public static Color textPrimary() {
        return color(Token.TEXT_PRIMARY);
    }

    public static Color textSecondary() {
        return color(Token.TEXT_SECONDARY);
    }

    public static Color border() {
        return color(Token.BORDER);
    }

    public static Color card() {
        return color(Token.CARD);
    }

    public static Color canvas() {
        return color(Token.CANVAS);
    }

    public static Color surface() {
        return color(Token.SURFACE);
    }

    public static Color ink() {
        return color(Token.INK);
    }

    // ================================================================ fonts

    /** Inter Regular at the given size. */
    public static Font font(float size) {
        return new Font(FONT_FAMILY, Font.PLAIN, Math.round(size)).deriveFont(size);
    }

    /** Inter SemiBold at the given size (used for headings and figures). */
    public static Font semibold(float size) {
        return new Font(FONT_FAMILY_SEMIBOLD, Font.PLAIN, Math.round(size)).deriveFont(size);
    }
}
