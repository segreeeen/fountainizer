package at.felixb.fountainizer.ui.editorui.editor;

import java.util.Objects;
import java.util.Optional;

/** A mark in the text from {@code from} to {@code to}, with what shows when the mouse rests on it. */
public record TextMark(int from, int to, TextMarkStyle style, Optional<String> tooltip) {

    public TextMark {
        if (from < 0 || to < from) {
            throw new IllegalArgumentException("A mark from " + from + " to " + to);
        }
        Objects.requireNonNull(style);
        Objects.requireNonNull(tooltip);
    }
}
