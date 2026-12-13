package at.felixb.fountainizer.ui.editorui.plugin;

import java.util.function.Consumer;

/**
 * Shows a value at most once for each frame on the screen: values that come between two frames are left out, and the
 * newest one is shown with the next frame. Used on the JavaFX thread.
 *
 * @param <T> the value
 */
final class FrameCoalescer<T> {

    private final Consumer<Runnable> nextFrame;
    private final Consumer<T> show;
    private T pending;
    private boolean planned;

    /**
     * @param nextFrame runs what it is given once, with the next frame
     * @param show      shows a value
     */
    FrameCoalescer(Consumer<Runnable> nextFrame, Consumer<T> show) {
        this.nextFrame = nextFrame;
        this.show = show;
    }

    /** Shows {@code value} with the next frame, unless a newer one comes before. */
    void submit(T value) {
        pending = value;
        if (!planned) {
            planned = true;
            nextFrame.accept(() -> {
                planned = false;
                T newest = pending;
                pending = null;
                show.accept(newest);
            });
        }
    }
}
