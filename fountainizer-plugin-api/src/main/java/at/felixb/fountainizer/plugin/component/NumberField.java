package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Variable;

import java.util.Objects;

/**
 * A field for a whole number between two limits, with arrows to count up and down. It shows
 * {@code number} and writes every change into it; a number outside the limits is not taken.
 */
public final class NumberField implements Component {

    private final Variable<Integer> number;
    private final int min;
    private final int max;

    private NumberField(Variable<Integer> number, int min, int max) {
        if (min > max) {
            throw new IllegalArgumentException("The lower limit " + min + " is above the upper one " + max);
        }
        this.number = Objects.requireNonNull(number);
        this.min = min;
        this.max = max;
    }

    /** @throws IllegalArgumentException if {@code min} is above {@code max} */
    public static NumberField of(Variable<Integer> number, int min, int max) {
        return new NumberField(number, min, max);
    }

    /** The number; null is shown as {@link #min()}. */
    public Variable<Integer> number() {
        return number;
    }

    /** The smallest number that can be entered. */
    public int min() {
        return min;
    }

    /** The largest number that can be entered. */
    public int max() {
        return max;
    }
}
