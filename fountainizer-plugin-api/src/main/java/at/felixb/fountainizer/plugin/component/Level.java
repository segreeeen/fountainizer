package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;

import java.util.Objects;

/**
 * A level from 0 to 1 as a bar, such as the loudness while speaking. Values below 0 count as 0, above 1
 * as 1.
 */
public final class Level implements Component {

    private final Value<Double> level;

    private Level(Value<Double> level) {
        this.level = Objects.requireNonNull(level);
    }

    /** A bar that follows {@code level}. */
    public static Level of(Value<Double> level) {
        return new Level(level);
    }

    /** The level, from 0 to 1; null is shown as 0. */
    public Value<Double> level() {
        return level;
    }
}
