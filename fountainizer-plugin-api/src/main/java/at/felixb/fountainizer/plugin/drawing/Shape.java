package at.felixb.fountainizer.plugin.drawing;

import at.felixb.fountainizer.plugin.component.Color;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * A shape of a {@link Drawing}: a line, a rectangle, a circle, a path or a text, in the units of the drawing. Made
 * with the factories; {@link #withFill}, {@link #withStroke} and {@link #id} give a copy with that changed.
 * <p>
 * A line has a stroke in the color of the text, one unit wide; the other shapes are filled with the color of the
 * text. Colors of the palette change with the palette.
 */
public final class Shape {

    /** The kinds of shapes. */
    public enum Kind {
        LINE, RECT, CIRCLE, PATH, TEXT
    }

    private final Kind kind;
    private final List<Double> numbers;
    private final String content;
    private final Color fill;
    private final Color stroke;
    private final double strokeWidth;
    private final String id;

    private Shape(Kind kind, List<Double> numbers, String content, Color fill, Color stroke, double strokeWidth,
                  String id) {
        this.kind = kind;
        this.numbers = numbers;
        this.content = content;
        this.fill = fill;
        this.stroke = stroke;
        this.strokeWidth = strokeWidth;
        this.id = id;
    }

    /** A line from {@code (x1, y1)} to {@code (x2, y2)}. */
    public static Shape line(double x1, double y1, double x2, double y2) {
        return new Shape(Kind.LINE, numbers(x1, y1, x2, y2), null, null, Color.TEXT, 1, null);
    }

    /**
     * A rectangle with its top left corner at {@code (x, y)}.
     *
     * @throws IllegalArgumentException if the width or the height is negative
     */
    public static Shape rect(double x, double y, double width, double height) {
        if (width < 0 || height < 0) {
            throw new IllegalArgumentException("A rectangle is not " + width + " by " + height);
        }
        return new Shape(Kind.RECT, numbers(x, y, width, height), null, Color.TEXT, null, 0, null);
    }

    /**
     * A circle around {@code (x, y)}.
     *
     * @throws IllegalArgumentException if the radius is negative
     */
    public static Shape circle(double x, double y, double radius) {
        if (radius < 0) {
            throw new IllegalArgumentException("A circle has no radius " + radius);
        }
        return new Shape(Kind.CIRCLE, numbers(x, y, radius), null, Color.TEXT, null, 0, null);
    }

    /** A path in the notation of SVG, such as {@code M0 10 L20 0 L40 10}, in the units of the drawing. */
    public static Shape path(String svg) {
        return new Shape(Kind.PATH, List.of(), Objects.requireNonNull(svg), Color.TEXT, null, 0, null);
    }

    /**
     * {@code text} with its base line at {@code y}, starting at {@code x}, {@code size} units high, in the font of the
     * editor.
     *
     * @throws IllegalArgumentException if the size is not more than 0
     */
    public static Shape text(double x, double y, String text, double size) {
        if (!(size > 0)) {
            throw new IllegalArgumentException("Text is more than 0 high, not " + size);
        }
        return new Shape(Kind.TEXT, numbers(x, y, size), Objects.requireNonNull(text), Color.TEXT, null, 0, null);
    }

    private static List<Double> numbers(double... values) {
        for (double value : values) {
            if (!Double.isFinite(value)) {
                throw new IllegalArgumentException("A shape is placed with finite numbers, not " + value);
            }
        }
        return java.util.Arrays.stream(values).boxed().toList();
    }

    /** The same, filled with {@code color}; null for no fill. */
    public Shape withFill(Color color) {
        return new Shape(kind, numbers, content, color, stroke, strokeWidth, id);
    }

    /**
     * The same, outlined in {@code color}, {@code width} units wide; null for no outline.
     *
     * @throws IllegalArgumentException if the width is negative
     */
    public Shape withStroke(Color color, double width) {
        if (width < 0 || !Double.isFinite(width)) {
            throw new IllegalArgumentException("An outline is not " + width + " wide");
        }
        return new Shape(kind, numbers, content, fill, color, width, id);
    }

    /** The same, with {@code id}: mouse events on it name it in {@link CanvasMouseEvent#shapeId()}. */
    public Shape withId(String id) {
        return new Shape(kind, numbers, content, fill, stroke, strokeWidth, Objects.requireNonNull(id));
    }

    /** What kind of shape it is. */
    public Kind kind() {
        return kind;
    }

    /**
     * Where it is, by kind: a line x1, y1, x2, y2; a rectangle x, y, width, height; a circle x, y, radius; a text
     * x, y, size; a path none.
     */
    public List<Double> numbers() {
        return numbers;
    }

    /** The SVG of a path or the text of a text; empty for the others. */
    public Optional<String> content() {
        return Optional.ofNullable(content);
    }

    /** The color it is filled with, if any. */
    public Optional<Color> fillColor() {
        return Optional.ofNullable(fill);
    }

    /** The color of its outline, if it has one. */
    public Optional<Color> strokeColor() {
        return Optional.ofNullable(stroke);
    }

    /** The width of its outline, in the units of the drawing. */
    public double strokeWidth() {
        return strokeWidth;
    }

    /** The name that mouse events on it give, if it has one. */
    public Optional<String> id() {
        return Optional.ofNullable(id);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Shape shape && shape.kind == kind && shape.numbers.equals(numbers)
                && Objects.equals(shape.content, content) && Objects.equals(shape.fill, fill)
                && Objects.equals(shape.stroke, stroke) && shape.strokeWidth == strokeWidth
                && Objects.equals(shape.id, id);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, numbers, content, fill, stroke, strokeWidth, id);
    }
}
