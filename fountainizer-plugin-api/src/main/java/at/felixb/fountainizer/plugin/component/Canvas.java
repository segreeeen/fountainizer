package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.drawing.CanvasKeyEvent;
import at.felixb.fountainizer.plugin.drawing.CanvasMouseEvent;
import at.felixb.fountainizer.plugin.drawing.Drawing;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A surface for what cannot be put together from the other building blocks, such as a wave form while dictating or a
 * time line of sounds. It shows the {@link Drawing} of {@code drawing} and draws it again when it changes, at most
 * once for each frame on the screen. It takes the width it is given; its height follows from the drawing.
 *
 * <pre>{@code
 * Canvas.of(waveform).withOnMouse(event -> event.shapeId().ifPresent(this::play))
 * }</pre>
 */
public final class Canvas implements Component {

    private final Value<Drawing> drawing;
    private final Consumer<CanvasMouseEvent> onMouse;
    private final Consumer<CanvasKeyEvent> onKey;

    private Canvas(Value<Drawing> drawing, Consumer<CanvasMouseEvent> onMouse, Consumer<CanvasKeyEvent> onKey) {
        this.drawing = Objects.requireNonNull(drawing);
        this.onMouse = onMouse;
        this.onKey = onKey;
    }

    /** A canvas that shows {@code drawing} and draws it again when it changes. */
    public static Canvas of(Value<Drawing> drawing) {
        return new Canvas(drawing, null, null);
    }

    /** A canvas that shows {@code drawing}, which does not change. */
    public static Canvas of(Drawing drawing) {
        return of(Value.of(Objects.requireNonNull(drawing)));
    }

    /** The same, telling {@code onMouse} on the plugin's thread what the mouse does on it. */
    public Canvas withOnMouse(Consumer<CanvasMouseEvent> onMouse) {
        return new Canvas(drawing, Objects.requireNonNull(onMouse), onKey);
    }

    /** The same, telling {@code onKey} on the plugin's thread what the keyboard does on it, once it was clicked. */
    public Canvas withOnKey(Consumer<CanvasKeyEvent> onKey) {
        return new Canvas(drawing, onMouse, Objects.requireNonNull(onKey));
    }

    /** What it shows. */
    public Value<Drawing> drawing() {
        return drawing;
    }

    /** What is told about the mouse, if anything. */
    public Optional<Consumer<CanvasMouseEvent>> onMouse() {
        return Optional.ofNullable(onMouse);
    }

    /** What is told about the keyboard, if anything. */
    public Optional<Consumer<CanvasKeyEvent>> onKey() {
        return Optional.ofNullable(onKey);
    }
}
