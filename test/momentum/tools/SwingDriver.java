package momentum.tools;

import java.awt.Component;
import java.awt.Container;
import java.awt.Window;
import java.lang.reflect.InvocationTargetException;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Predicate;

import javax.accessibility.AccessibleContext;
import javax.swing.AbstractButton;
import javax.swing.JComponent;
import javax.swing.JDialog;
import javax.swing.SwingUtilities;

import momentum.components.SegmentedControl;

/**
 * Small helper for driving the real Swing interface from a tool: finding components
 * (by type, text or accessible name), clicking buttons, waiting for dialogs and letting
 * queued events run. Everything that touches Swing is executed on the Event Dispatch Thread.
 */
final class SwingDriver {

    private SwingDriver() {
    }

    // ================================================================ threading

    static void onEdt(Runnable runnable) throws InterruptedException, InvocationTargetException {
        SwingUtilities.invokeAndWait(runnable);
    }

    static <T> T onEdt(Callable<T> callable) throws Exception {
        AtomicReference<T> result = new AtomicReference<>();
        AtomicReference<Exception> failure = new AtomicReference<>();
        SwingUtilities.invokeAndWait(() -> {
            try {
                result.set(callable.call());
            } catch (Exception e) {
                failure.set(e);
            }
        });
        if (failure.get() != null) {
            throw failure.get();
        }
        return result.get();
    }

    /** Lets queued layout and repaint events run. */
    static void settle(long millis) throws Exception {
        for (int i = 0; i < 4; i++) {
            SwingUtilities.invokeAndWait(() -> {
                for (Window window : Window.getWindows()) {
                    if (window.isShowing()) {
                        window.validate();
                    }
                }
            });
            Thread.sleep(Math.max(1, millis / 4));
        }
    }

    static void settle() throws Exception {
        settle(200);
    }

    /** Waits until a condition (checked on the EDT) becomes true. */
    static void waitFor(String what, Callable<Boolean> condition, long timeoutMillis) throws Exception {
        long deadline = System.currentTimeMillis() + timeoutMillis;
        while (!onEdt(condition)) {
            if (System.currentTimeMillis() > deadline) {
                throw new IllegalStateException("Timed out waiting for " + what);
            }
            Thread.sleep(50);
        }
    }

    /** Waits for a visible modal dialog whose title matches. */
    static JDialog waitForDialog(String title) throws Exception {
        long deadline = System.currentTimeMillis() + 10_000;
        while (System.currentTimeMillis() < deadline) {
            JDialog found = onEdt(() -> {
                for (Window window : Window.getWindows()) {
                    if (window instanceof JDialog dialog && dialog.isShowing()
                            && (title == null || title.equals(dialog.getTitle()))) {
                        return dialog;
                    }
                }
                return null;
            });
            if (found != null) {
                settle(100);
                return found;
            }
            Thread.sleep(50);
        }
        throw new IllegalStateException("Dialog \"" + title + "\" did not open.");
    }

    /**
     * Runs an action later on the EDT. Used for clicks that open a modal dialog: a modal
     * dialog blocks the event that opened it, so the click must not be awaited.
     */
    static void later(Runnable runnable) {
        SwingUtilities.invokeLater(runnable);
    }

    static void waitUntilClosed(JDialog dialog) throws Exception {
        waitFor("dialog \"" + dialog.getTitle() + "\" to close", () -> !dialog.isShowing(), 10_000);
        settle(100);
    }

    /** All visible label and button text inside a container, joined with " | " (HTML tags removed). */
    static String visibleText(Container root) throws Exception {
        return onEdt(() -> textIn(root));
    }

    /** Same as {@link #visibleText} but for code that is already running on the EDT. */
    static String textIn(Container root) {
        StringBuilder text = new StringBuilder();
        for (javax.swing.JLabel label : findAll(root, javax.swing.JLabel.class, c -> c.isShowing())) {
            if (label.getText() != null && !label.getText().isBlank()) {
                text.append(label.getText().replaceAll("<[^>]*>", "")).append(" | ");
            }
        }
        return text.toString();
    }

    static boolean anyDialogShowing() throws Exception {
        return onEdt(() -> {
            for (Window window : Window.getWindows()) {
                if (window instanceof JDialog && window.isShowing()) {
                    return true;
                }
            }
            return false;
        });
    }

    // ================================================================ searching

    static <T extends Component> T find(Container root, Class<T> type, Predicate<T> condition) {
        T found = findOrNull(root, type, condition);
        if (found == null) {
            throw new IllegalStateException("No matching " + type.getSimpleName() + " found");
        }
        return found;
    }

    static <T extends Component> T findOrNull(Container root, Class<T> type, Predicate<T> condition) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && condition.test(type.cast(child))) {
                return type.cast(child);
            }
            if (child instanceof Container container) {
                T found = findOrNull(container, type, condition);
                if (found != null) {
                    return found;
                }
            }
        }
        return null;
    }

    static <T extends Component> List<T> findAll(Container root, Class<T> type, Predicate<T> condition) {
        List<T> result = new ArrayList<>();
        collect(root, type, condition, result);
        return result;
    }

    private static <T extends Component> void collect(Container root, Class<T> type, Predicate<T> condition,
                                                      List<T> result) {
        for (Component child : root.getComponents()) {
            if (type.isInstance(child) && condition.test(type.cast(child))) {
                result.add(type.cast(child));
            }
            if (child instanceof Container container) {
                collect(container, type, condition, result);
            }
        }
    }

    /** Finds an input by its accessible name (the text of the label linked to it). */
    static <T extends JComponent> T byLabel(Container root, Class<T> type, String label) {
        return find(root, type, c -> {
            AccessibleContext context = c.getAccessibleContext();
            return c.isShowing() && context != null && label.equals(context.getAccessibleName());
        });
    }

    static void click(Container root, String text) {
        find(root, AbstractButton.class, b -> text.equals(b.getText()) && b.isShowing() && b.isEnabled()).doClick();
    }

    /** Clicks a button identified by its tooltip/accessible name (icon buttons have no text). */
    static void clickNamed(Container root, String accessibleName) {
        find(root, AbstractButton.class, b -> b.isShowing() && b.isEnabled()
                && accessibleName.equals(b.getAccessibleContext().getAccessibleName())).doClick();
    }

    /** Selects the option of a segmented control as if the user clicked it. */
    @SuppressWarnings({"unchecked", "rawtypes"})
    static void choose(Container root, String optionText) {
        SegmentedControl control = find(root, SegmentedControl.class, (SegmentedControl c) -> {
            if (!c.isShowing()) {
                return false;
            }
            for (Object option : c.getOptions()) {
                if (option.toString().equals(optionText)) {
                    return true;
                }
            }
            return false;
        });
        for (Object option : control.getOptions()) {
            if (option.toString().equals(optionText)) {
                control.setSelected(option, true);
                return;
            }
        }
    }
}
