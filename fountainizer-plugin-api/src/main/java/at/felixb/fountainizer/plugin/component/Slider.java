package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A knob to slide between two limits, such as a volume. It shows {@code value} and writes every change
 * into it while the knob is dragged.
 */
public final class Slider implements Component {

    private final Variable<Double> value;
    private final double min;
    private final double max;

    private Slider(Variable<Double> value, double min, double max) {
        if (!(min < max)) {
            throw new IllegalArgumentException("The lower limit " + min + " must be below the upper one " + max);
        }
        this.value = Objects.requireNonNull(value);
        this.min = min;
        this.max = max;
    }

    /** @throws IllegalArgumentException if {@code min} is not below {@code max} */
    public static Slider of(Variable<Double> value, double min, double max) {
        return new Slider(value, min, max);
    }

    /** The value; null is shown as {@link #min()}. */
    public Variable<Double> value() {
        return value;
    }

    /** The value at the left end. */
    public double min() {
        return min;
    }

    /** The value at the right end. */
    public double max() {
        return max;
    }
}
