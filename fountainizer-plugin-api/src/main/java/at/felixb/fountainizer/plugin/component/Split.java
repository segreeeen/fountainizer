package at.felixb.fountainizer.plugin.component;

import java.util.Objects;

/** Two components next to each other or one above the other, with a border between them to drag. */
public final class Split implements Component {

    private final Component first;
    private final Component second;
    private final boolean vertical;
    private final double position;

    private Split(Component first, Component second, boolean vertical, double position) {
        if (!(position >= 0 && position <= 1)) {
            throw new IllegalArgumentException("The position of a split is from 0 to 1, not " + position);
        }
        this.first = Objects.requireNonNull(first);
        this.second = Objects.requireNonNull(second);
        this.vertical = vertical;
        this.position = position;
    }

    /** {@code left} and {@code right}, next to each other, the border in the middle. */
    public static Split sideBySide(Component left, Component right) {
        return new Split(left, right, false, 0.5);
    }

    /** {@code top} above {@code bottom}, the border in the middle. */
    public static Split aboveEachOther(Component top, Component bottom) {
        return new Split(top, bottom, true, 0.5);
    }

    /**
     * The same, with the border at first at {@code position}: 0 is the left or top end, 1 the right or bottom one.
     *
     * @throws IllegalArgumentException if {@code position} is not from 0 to 1
     */
    public Split withPosition(double position) {
        return new Split(first, second, vertical, position);
    }

    /** The left or the top one. */
    public Component first() {
        return first;
    }

    /** The right or the bottom one. */
    public Component second() {
        return second;
    }

    /** Whether one is above the other. */
    public boolean isVertical() {
        return vertical;
    }

    /** Where the border is at first, from 0 at the left or top to 1 at the right or bottom. */
    public double position() {
        return position;
    }
}
