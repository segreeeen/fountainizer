package at.felixb.fountainizer.plugin.drawing;

import java.util.List;
import java.util.Objects;

/**
 * What a {@link at.felixb.fountainizer.plugin.component.Canvas} shows: shapes on a surface of {@code width} by
 * {@code height} units, the first one at the bottom. The canvas takes the width it is given and scales the drawing
 * evenly to it, so its height follows from the ratio of {@code width} to {@code height}; what lies outside the
 * surface is cut off.
 */
public final class Drawing {

    private final double width;
    private final double height;
    private final List<Shape> shapes;

    private Drawing(double width, double height, List<Shape> shapes) {
        this.width = width;
        this.height = height;
        this.shapes = shapes;
    }

    /**
     * A drawing of {@code shapes}, the first one at the bottom.
     *
     * @throws IllegalArgumentException if the width or the height is not more than 0
     */
    public static Drawing of(double width, double height, List<Shape> shapes) {
        if (!(width > 0) || !(height > 0) || !Double.isFinite(width) || !Double.isFinite(height)) {
            throw new IllegalArgumentException("A drawing is more than 0 wide and high, not " + width + " by "
                    + height);
        }
        List<Shape> copy = List.copyOf(shapes);
        return new Drawing(width, height, copy);
    }

    /** An empty drawing of {@code width} by {@code height} units. */
    public static Drawing empty(double width, double height) {
        return of(width, height, List.of());
    }

    /** The width, in its own units. */
    public double width() {
        return width;
    }

    /** The height, in its own units. */
    public double height() {
        return height;
    }

    /** The shapes, the first one at the bottom. */
    public List<Shape> shapes() {
        return shapes;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Drawing drawing && drawing.width == width && drawing.height == height
                && drawing.shapes.equals(shapes);
    }

    @Override
    public int hashCode() {
        return Objects.hash(width, height, shapes);
    }
}
