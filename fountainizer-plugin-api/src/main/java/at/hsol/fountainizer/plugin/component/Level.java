package at.hsol.fountainizer.plugin.component;

import at.hsol.fountainizer.plugin.Value;

import java.util.Objects;

/**
 * A level from 0 to 1 as a bar (spec 7.8), such as the loudness while speaking. Values below 0 count as 0, above 1
 * as 1.
 */
public final class Level implements Component {

    private final Value<Double> level;

    private Level(Value<Double> level) {
        this.level = Objects.requireNonNull(level);
    }

    public static Level of(Value<Double> level) {
        return new Level(level);
    }

    public Value<Double> level() {
        return level;
    }
}
