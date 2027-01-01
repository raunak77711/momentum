package momentum;

import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.time.Clock;
import java.time.LocalDateTime;

import javax.swing.SwingUtilities;

import momentum.components.Dialogs;
import momentum.controller.NavigationController;
import momentum.controller.SettingsController;
import momentum.util.FileHandler;
import momentum.util.ThemeManager;
import momentum.view.MainFrame;

/**
 * Entry point of Momentum. Everything that touches Swing is started on the Event
 * Dispatch Thread, as Swing requires.
 */
public final class Main {

    private Main() {
    }

    public static void main(String[] args) {
        SwingUtilities.invokeLater(Main::startApplication);
    }

    private static void startApplication() {
        FileHandler fileHandler = new FileHandler(FileHandler.defaultDataDir());
        SettingsController settings = new SettingsController(fileHandler);
        ThemeManager.install(settings.isDarkTheme());
        installErrorHandler(fileHandler.getDataDir().resolve("momentum-error.log"));

        MainFrame frame = new MainFrame();
        new NavigationController(frame, fileHandler, settings, Clock.systemDefaultZone()).start();
    }

    /**
     * Unexpected errors are written to a log file for the developer and the user sees a
     * short message instead of a stack trace.
     */
    private static void installErrorHandler(Path logFile) {
        Thread.setDefaultUncaughtExceptionHandler((thread, error) -> {
            StringWriter trace = new StringWriter();
            error.printStackTrace(new PrintWriter(trace));
            try {
                Files.createDirectories(logFile.getParent());
                Files.writeString(logFile, LocalDateTime.now() + " [" + thread.getName() + "]\n" + trace + "\n",
                        StandardCharsets.UTF_8, StandardOpenOption.CREATE, StandardOpenOption.APPEND);
            } catch (IOException e) {
                System.err.println("Error log could not be written: " + e.getMessage());
            }
            System.err.print(trace);
            SwingUtilities.invokeLater(() -> Dialogs.message(null, "Something went wrong",
                    "Momentum ran into an unexpected problem. Your saved data is safe; the last action may not "
                            + "have finished.\n\nDetails were written to " + logFile.toAbsolutePath() + ".", true));
        });
    }
}
