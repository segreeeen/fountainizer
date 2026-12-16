package at.felixb.fountainizer.core.api.parser.extension;

import at.felixb.fountainizer.core.api.types.LineType;

import java.util.Optional;

/**
 * What a {@link LineRule} sees of a line and its neighbors, and how it answers. Lines that contain only comments are
 * skipped, as if they were not there.
 */
public interface LineContext {

    /** The text of the line, as written, without comments. */
    String text();

    /** The type of the line before, as the parser found it; empty at the start of the body. */
    Optional<LineType> previousType();

    /** The text of the line before, as the parser left it; empty if there is none. */
    String previousText();

    /** The text of the line after, as written; empty if there is none. */
    String nextText();

    /** Whether the line before is empty, or there is none. */
    boolean emptyLineBefore();

    /** Whether the line after is empty, or there is none. */
    boolean emptyLineAfter();

    /** The answer that the line is of {@code type}, without a marker. */
    Match match(CustomLineType type);

    /**
     * The answer that the line is of {@code type}, and that its first {@code markerLength} characters are the marker.
     *
     * @throws IllegalArgumentException if {@code markerLength} is negative
     */
    Match match(CustomLineType type, int markerLength);
}
