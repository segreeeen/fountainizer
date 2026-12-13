package at.felixb.fountainizer.plugin.drawing;

import at.felixb.fountainizer.plugin.action.Modifier;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What the mouse did on a canvas.
 *
 * @param kind       what happened
 * @param x          where, in the units of the drawing
 * @param y          where, in the units of the drawing
 * @param shapeId    the id of the top shape there that has one, if any
 * @param button     the button pressed, released or clicked, or held while dragging; {@link MouseButton#NONE} for
 *                   the wheel
 * @param clickCount 2 for a double click; 0 for other kinds than {@link Kind#CLICKED}
 * @param wheel      the notches the wheel turned, more than 0 away from the user; 0 for other kinds than
 *                   {@link Kind#WHEEL}
 * @param modifiers  the keys held down
 */
public record CanvasMouseEvent(Kind kind, double x, double y, Optional<String> shapeId, MouseButton button,
                               int clickCount, double wheel, Set<Modifier> modifiers) {

    /** What the mouse did. */
    public enum Kind {
        PRESSED,
        /**
         * Moved with a button held down. When the plugin's thread is busy, it gets only the newest of the drags that
         * came meanwhile.
         */
        DRAGGED,
        RELEASED,
        /** Pressed and released at the same place. */
        CLICKED,
        WHEEL
    }

    public CanvasMouseEvent {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(shapeId);
        Objects.requireNonNull(button);
        modifiers = Set.copyOf(modifiers);
    }
}
