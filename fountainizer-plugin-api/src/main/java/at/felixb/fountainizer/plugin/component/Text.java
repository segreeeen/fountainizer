package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.Value;

import java.util.Objects;

/**
 * A text, fixed or from a {@link Value} that it follows. A long text wraps at the edge of its space.
 *
 * <pre>{@code
 * Column.of(Text.heading("Participants"), Text.of(names), Text.dimmed("3 online"));
 * }</pre>
 */
public final class Text implements Component {

    /** How a text looks. */
    public enum Style {
        /** Like the other texts of the editor's panes. */
        NORMAL,
        /** Bigger and bold, above what it is about. */
        HEADING,
        /** Paler, for what is less important, such as a hint. */
        DIMMED,
        /** In the color the editor uses for warnings. */
        WARNING,
        /** In the color the editor uses for errors. */
        ERROR
    }

    private final Value<String> text;
    private final Style style;

    private Text(Value<String> text, Style style) {
        this.text = Objects.requireNonNull(text);
        this.style = style;
    }

    /** {@code text} like the other texts of the editor's panes. */
    public static Text of(String text) {
        return of(Value.of(Objects.requireNonNull(text)));
    }

    /** A text that follows {@code text}, like the other texts of the editor's panes. */
    public static Text of(Value<String> text) {
        return new Text(text, Style.NORMAL);
    }

    /** {@code text} as a heading: bigger and bold. */
    public static Text heading(String text) {
        return heading(Value.of(Objects.requireNonNull(text)));
    }

    /** A heading that follows {@code text}. */
    public static Text heading(Value<String> text) {
        return new Text(text, Style.HEADING);
    }

    /** {@code text}, paler, for what is less important, such as a hint. */
    public static Text dimmed(String text) {
        return dimmed(Value.of(Objects.requireNonNull(text)));
    }

    /** A paler text that follows {@code text}. */
    public static Text dimmed(Value<String> text) {
        return new Text(text, Style.DIMMED);
    }

    /** {@code text} in the color the editor uses for warnings. */
    public static Text warning(String text) {
        return warning(Value.of(Objects.requireNonNull(text)));
    }

    /** A warning that follows {@code text}. */
    public static Text warning(Value<String> text) {
        return new Text(text, Style.WARNING);
    }

    /** {@code text} in the color the editor uses for errors. */
    public static Text error(String text) {
        return error(Value.of(Objects.requireNonNull(text)));
    }

    /** An error that follows {@code text}. */
    public static Text error(Value<String> text) {
        return new Text(text, Style.ERROR);
    }

    /** The text; null is shown as an empty text. */
    public Value<String> text() {
        return text;
    }

    /** How it looks. */
    public Style style() {
        return style;
    }
}
