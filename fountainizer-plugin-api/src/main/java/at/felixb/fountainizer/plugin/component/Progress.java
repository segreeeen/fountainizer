package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;

import java.util.Objects;

/**
 * How far something is, as a bar from 0 to 1, such as a download. While it is not known how far, the bar
 * moves without showing a share: for a value below 0, such as {@link #UNKNOWN}.
 */
public final class Progress implements Component {

    /** A value for "not known how far". */
    public static final double UNKNOWN = -1;

    private final Value<Double> done;

    private Progress(Value<Double> done) {
        this.done = Objects.requireNonNull(done);
    }

    /** Follows {@code done}: from 0 to 1, or below 0 while it is not known. */
    public static Progress of(Value<Double> done) {
        return new Progress(done);
    }

    /** A bar that only shows that something is going on. */
    public static Progress unknown() {
        return new Progress(Value.of(UNKNOWN));
    }

    /** How far it is, from 0 to 1, or below 0 while it is not known; null counts as not known. */
    public Value<Double> done() {
        return done;
    }
}
