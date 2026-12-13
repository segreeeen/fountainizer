package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.plugin.component.Color;

import java.util.Objects;

/**
 * How a {@link Mark} looks in the editor: one of a few fixed kinds, in a color. A color of the palette, such as
 * {@link Color#TRANSITION}, changes with the palette and fits the light and the dark ones alike.
 */
public final class MarkStyle {

    /** The kinds of marks. */
    public enum Kind {
        /** A wavy line under the text, as for a word that is spelled wrong. */
        WAVY,
        /** A straight line under the text. */
        UNDERLINE,
        /** The color behind the text, light enough that the text can still be read. */
        BACKGROUND
    }

    private final Kind kind;
    private final Color color;

    private MarkStyle(Kind kind, Color color) {
        this.kind = kind;
        this.color = Objects.requireNonNull(color);
    }

    /** A wavy line under the text in {@code color}. */
    public static MarkStyle wavy(Color color) {
        return new MarkStyle(Kind.WAVY, color);
    }

    /** A straight line under the text in {@code color}. */
    public static MarkStyle underline(Color color) {
        return new MarkStyle(Kind.UNDERLINE, color);
    }

    /** {@code color} behind the text, shown light enough that the text can still be read. */
    public static MarkStyle background(Color color) {
        return new MarkStyle(Kind.BACKGROUND, color);
    }

    /** How the mark looks. */
    public Kind kind() {
        return kind;
    }

    /** The color of the line or of the background. */
    public Color color() {
        return color;
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof MarkStyle style && style.kind == kind && style.color.equals(color);
    }

    @Override
    public int hashCode() {
        return Objects.hash(kind, color);
    }

    @Override
    public String toString() {
        return kind + " " + color;
    }
}
