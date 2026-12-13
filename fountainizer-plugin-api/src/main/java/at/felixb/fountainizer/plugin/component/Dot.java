package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;

import java.util.Objects;

/** A small round dot in a color, such as the color of a person next to their name. */
public final class Dot implements Component {

    private final Value<Color> color;

    private Dot(Value<Color> color) {
        this.color = Objects.requireNonNull(color);
    }

    /** A dot in {@code color}. */
    public static Dot of(Color color) {
        return new Dot(Value.of(Objects.requireNonNull(color)));
    }

    /** A dot that follows {@code color}. */
    public static Dot of(Value<Color> color) {
        return new Dot(color);
    }

    /** The color; null is shown as no dot. */
    public Value<Color> color() {
        return color;
    }
}
