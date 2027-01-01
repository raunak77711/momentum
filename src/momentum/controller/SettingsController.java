package momentum.controller;

import java.io.IOException;
import java.util.Properties;

import momentum.util.FileHandler;

/**
 * App-wide preferences that are not tied to one user's records: the colour theme and
 * the last username, which the login screen fills in for convenience.
 */
public class SettingsController {

    public static final String THEME_LIGHT = "light";
    public static final String THEME_DARK = "dark";

    private final FileHandler fileHandler;
    private final Properties settings;

    public SettingsController(FileHandler fileHandler) {
        this.fileHandler = fileHandler;
        this.settings = fileHandler.loadSettings();
    }

    public boolean isDarkTheme() {
        return THEME_DARK.equals(settings.getProperty("theme", THEME_LIGHT));
    }

    public void setDarkTheme(boolean dark) throws IOException {
        settings.setProperty("theme", dark ? THEME_DARK : THEME_LIGHT);
        fileHandler.saveSettings(settings);
    }

    public String getLastUsername() {
        return settings.getProperty("lastUsername", "");
    }

    public void setLastUsername(String username) throws IOException {
        settings.setProperty("lastUsername", username);
        fileHandler.saveSettings(settings);
    }

    /** Full path of the folder where the data files are kept (used by "Open folder"). */
    public String getDataLocation() {
        return fileHandler.getDataDir().toAbsolutePath().normalize().toString();
    }

    /**
     * The data folder for display, with the user's home folder shortened to "~" so the
     * Windows account name is not shown on screen (or in screenshots).
     */
    public String getDisplayDataLocation() {
        String location = getDataLocation();
        String home = System.getProperty("user.home");
        if (home != null && !home.isEmpty() && location.startsWith(home)) {
            return "~" + location.substring(home.length());
        }
        return location;
    }
}
