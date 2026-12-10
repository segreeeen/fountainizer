package at.hsol.fountainizer.ui.editorui.editor;

import java.util.Objects;

/**
 * One replacement in the text (plugin spec, 8.3): at {@code from}, {@code removedLength} characters went and
 * {@code inserted} came. The position is in the text as it was just before this replacement.
 */
public record TextChange(int from, int removedLength, String inserted) {

    public TextChange {
        if (from < 0 || removedLength < 0) {
            throw new IllegalArgumentException("A change at " + from + " removing " + removedLength);
        }
        Objects.requireNonNull(inserted);
    }

    /** By how much the text after the change moves. */
    int shift() {
        return inserted.length() - removedLength;
    }
}
