package at.hsol.fountainizer.ui.editorui.editor;

import java.util.Objects;

/**
 * A replacement by position and length, without the text it removes (plugin spec, 8.3: {@code Change}): at
 * {@code from}, {@code removedLength} characters go and {@code inserted} comes. Changes from elsewhere come so, and
 * so are changes moved through others ({@link ChangeTransform}), whose removed text is known only once they are
 * made.
 */
public record Splice(int from, int removedLength, String inserted) {

    public Splice {
        if (from < 0 || removedLength < 0) {
            throw new IllegalArgumentException("A change at " + from + " removing " + removedLength);
        }
        Objects.requireNonNull(inserted);
    }

    public static Splice of(TextChange change) {
        return new Splice(change.from(), change.removedLength(), change.inserted());
    }

    /** Where the removed text ended. */
    int end() {
        return from + removedLength;
    }

    /** By how much the text after it moves. */
    int shift() {
        return inserted.length() - removedLength;
    }

    /** Whether it changes nothing at all. */
    boolean isEmpty() {
        return removedLength == 0 && inserted.isEmpty();
    }
}
