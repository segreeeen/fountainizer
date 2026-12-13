package at.felixb.fountainizer.plugin.drawing;

import at.felixb.fountainizer.plugin.action.Key;
import at.felixb.fountainizer.plugin.action.Modifier;

import java.util.Objects;
import java.util.Optional;
import java.util.Set;

/**
 * What the keyboard did on a canvas; the canvas gets the keyboard when it is clicked.
 *
 * @param kind      what happened
 * @param key       the key pressed or released, if it is one of {@link Key}; empty for {@link Kind#TYPED}
 * @param text      the character typed, for {@link Kind#TYPED}; empty for the others
 * @param modifiers the keys held down
 */
public record CanvasKeyEvent(Kind kind, Optional<Key> key, String text, Set<Modifier> modifiers) {

    /** What the keyboard did. */
    public enum Kind {
        PRESSED, RELEASED,
        /** A character was typed, as it comes out on the keyboard layout. */
        TYPED
    }

    public CanvasKeyEvent {
        Objects.requireNonNull(kind);
        Objects.requireNonNull(key);
        Objects.requireNonNull(text);
        modifiers = Set.copyOf(modifiers);
    }
}
