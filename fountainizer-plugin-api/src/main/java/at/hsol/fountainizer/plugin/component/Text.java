package at.hsol.fountainizer.plugin.component;

import at.hsol.fountainizer.plugin.Value;

import java.util.Objects;

/**
 * A text (spec 7.8), fixed or from a {@link Value} that it follows. A long text wraps at the edge of its space.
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

    public static Text of(String text) {
        return of(Value.of(Objects.requireNonNull(text)));
    }

    public static Text of(Value<String> text) {
        return new Text(text, Style.NORMAL);
    }

    public static Text heading(String text) {
        return heading(Value.of(Objects.requireNonNull(text)));
    }

    public static Text heading(Value<String> text) {
        return new Text(text, Style.HEADING);
    }

    public static Text dimmed(String text) {
        return dimmed(Value.of(Objects.requireNonNull(text)));
    }

    public static Text dimmed(Value<String> text) {
        return new Text(text, Style.DIMMED);
    }

    public static Text warning(String text) {
        return warning(Value.of(Objects.requireNonNull(text)));
    }

    public static Text warning(Value<String> text) {
        return new Text(text, Style.WARNING);
    }

    public static Text error(String text) {
        return error(Value.of(Objects.requireNonNull(text)));
    }

    public static Text error(Value<String> text) {
        return new Text(text, Style.ERROR);
    }

    /** The text; null is shown as an empty text. */
    public Value<String> text() {
        return text;
    }

    public Style style() {
        return style;
    }
}
