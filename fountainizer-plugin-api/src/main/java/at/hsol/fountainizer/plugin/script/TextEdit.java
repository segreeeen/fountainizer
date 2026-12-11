package at.hsol.fountainizer.plugin.script;

import java.util.Objects;

/** A replacement a plugin asks for (spec 8.2): the text from {@code from} to {@code to} becomes {@code text}. */
public record TextEdit(int from, int to, String text) {

    public TextEdit {
        if (from < 0 || to < from) {
            throw new IllegalArgumentException("An edit from " + from + " to " + to);
        }
        Objects.requireNonNull(text);
    }

    /** Inserts {@code text} at {@code position}. */
    public static TextEdit insert(int position, String text) {
        return new TextEdit(position, position, text);
    }

    /** Removes the text from {@code from} to {@code to}. */
    public static TextEdit remove(int from, int to) {
        return new TextEdit(from, to, "");
    }
}
