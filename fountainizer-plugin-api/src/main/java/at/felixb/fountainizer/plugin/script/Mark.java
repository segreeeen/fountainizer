package at.felixb.fountainizer.plugin.script;

import java.util.Objects;
import java.util.Optional;

/**
 * A note drawn into the text from {@code from} to {@code to}, such as a wavy line under a word: it changes how the
 * text looks in the editor, not the text. Its {@code tooltip} shows when the mouse rests on it.
 *
 * @param from    where it starts in the text
 * @param to      where it ends; not before {@code from}. A mark where both are the same is not shown.
 * @param style   how it looks
 * @param tooltip what shows when the mouse rests on it, if anything
 */
public record Mark(int from, int to, MarkStyle style, Optional<String> tooltip) {

    /**
     * @throws IllegalArgumentException if {@code from} is negative or {@code to} is before it
     */
    public Mark {
        if (from < 0 || to < from) {
            throw new IllegalArgumentException("A mark goes from a position to the same or a later one, not from "
                    + from + " to " + to);
        }
        Objects.requireNonNull(style);
        Objects.requireNonNull(tooltip);
    }

    /** A mark without a tooltip. */
    public static Mark of(int from, int to, MarkStyle style) {
        return new Mark(from, to, style, Optional.empty());
    }

    /** A mark with {@code tooltip}, which shows when the mouse rests on it. */
    public static Mark of(int from, int to, MarkStyle style, String tooltip) {
        return new Mark(from, to, style, Optional.of(tooltip));
    }
}
