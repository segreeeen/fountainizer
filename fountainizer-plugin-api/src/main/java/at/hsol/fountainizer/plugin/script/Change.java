package at.hsol.fountainizer.plugin.script;

import java.util.Objects;

/**
 * One replacement in the text (spec 8.3): at {@code from}, {@code removedLength} characters went and {@code inserted}
 * came. The position is in the text as it was just before this replacement.
 */
public record Change(int from, int removedLength, String inserted) {

    public Change {
        if (from < 0 || removedLength < 0) {
            throw new IllegalArgumentException("A change at " + from + " removing " + removedLength);
        }
        Objects.requireNonNull(inserted);
    }
}
