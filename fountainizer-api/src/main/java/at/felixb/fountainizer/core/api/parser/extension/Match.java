package at.felixb.fountainizer.core.api.parser.extension;

import java.util.Objects;

/**
 * What a {@link LineRule} found: the line is of {@code type}, and its first {@code markerLength} characters are the
 * marker of the type (such as {@code SOUND:}), which is printed only if the type says so.
 *
 * @param type         one of the types its extension has
 * @param markerLength the length of the marker at the start of the line's text; 0 without one
 */
public record Match(CustomLineType type, int markerLength) {

    /**
     * @throws IllegalArgumentException if {@code markerLength} is negative
     */
    public Match {
        Objects.requireNonNull(type);
        if (markerLength < 0) {
            throw new IllegalArgumentException("The length of a marker cannot be negative: " + markerLength);
        }
    }

    /** The line is of {@code type}, without a marker. */
    public static Match of(CustomLineType type) {
        return new Match(type, 0);
    }

    /** The line is of {@code type}, and its first {@code markerLength} characters are the marker. */
    public static Match of(CustomLineType type, int markerLength) {
        return new Match(type, markerLength);
    }
}
