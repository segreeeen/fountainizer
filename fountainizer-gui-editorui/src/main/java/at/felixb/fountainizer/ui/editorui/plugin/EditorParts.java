package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.ui.editorui.extension.Registration;
import javafx.application.Platform;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

/**
 * What one plugin added to the editor's registers. A plugin adds from its own thread; the registers are changed on
 * the JavaFX thread, so each addition waits there for its turn. When the plugin stops, or fails to start, everything
 * it added is taken away at once.
 */
final class EditorParts {

    /** Changed on the JavaFX thread only. */
    private final List<Registration> held = new ArrayList<>();
    private boolean removed;

    /**
     * Adds a part on the JavaFX thread. Call from any thread.
     *
     * @param adding adds the part to a register, on the JavaFX thread, and gives what takes it away again
     * @return for the plugin: takes the part away again, also if it is not added yet
     */
    at.felixb.fountainizer.plugin.Registration add(Supplier<Registration> adding) {
        AtomicReference<Registration> added = new AtomicReference<>();
        Platform.runLater(() -> {
            if (!removed) {
                Registration registration = adding.get();
                held.add(registration);
                added.set(registration);
            }
        });
        return () -> Platform.runLater(() -> {
            Registration registration = added.getAndSet(null);
            if (registration != null) {
                held.remove(registration);
                registration.close();
            }
        });
    }

    /**
     * Holds a part that is added already, so that it is taken away with the others. If they are taken away already,
     * the part goes at once. Call from any thread.
     * <p>
     * Such a part is added on the plugin's thread, to a register that may be changed from any thread. The plugin's
     * registration takes it away at once on the thread that closes it, in the same way: a plugin can replace a part
     * by closing it and adding one with the same id right after. The part is closed only once, whoever closes it.
     *
     * @return for the plugin: takes the part away again
     */
    at.felixb.fountainizer.plugin.Registration hold(Registration added) {
        Registration once = closingOnce(added);
        Platform.runLater(() -> {
            if (removed) {
                once.close();
            } else {
                held.add(once);
            }
        });
        return () -> {
            once.close();
            Platform.runLater(() -> held.remove(once));
        };
    }

    /** {@code registration}, closed at the first call only. */
    private static Registration closingOnce(Registration registration) {
        AtomicBoolean closed = new AtomicBoolean();
        return () -> {
            if (closed.compareAndSet(false, true)) {
                registration.close();
            }
        };
    }

    /** Takes everything away, and keeps what is still to be added from being added. Call on the JavaFX thread. */
    void removeAll() {
        removed = true;
        List.copyOf(held).reversed().forEach(Registration::close);
        held.clear();
    }
}
