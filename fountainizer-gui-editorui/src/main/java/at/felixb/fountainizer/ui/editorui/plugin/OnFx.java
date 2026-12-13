package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.internal.Live;
import javafx.application.Platform;

import java.util.concurrent.atomic.AtomicBoolean;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * Brings the values of plugins onto the JavaFX thread, where they are shown. When a value changes faster than the
 * JavaFX thread shows it, only its newest state is shown, so nothing flickers and nothing piles up.
 */
final class OnFx {

    private OnFx() {
    }

    /**
     * Calls {@code show} on the JavaFX thread with the value of {@code live} now, if it is known, and with every new
     * one. Stops when the scope of {@code live} is closed, or when the returned registration is.
     */
    static <T> Registration follow(Live<T> live, Consumer<? super T> show) {
        AtomicReference<Box<T>> newest = new AtomicReference<>();
        AtomicBoolean asked = new AtomicBoolean();
        AtomicBoolean stopped = new AtomicBoolean();
        Registration listening = live.listen(true, value -> {
            newest.set(new Box<>(value));
            if (asked.compareAndSet(false, true)) {
                Platform.runLater(() -> {
                    asked.set(false);
                    Box<T> box = newest.getAndSet(null);
                    if (box != null && !stopped.get()) {
                        show.accept(box.value());
                    }
                });
            }
        });
        return () -> {
            stopped.set(true);
            listening.close();
        };
    }

    /** A value that may be null itself. */
    private record Box<T>(T value) {
    }
}
