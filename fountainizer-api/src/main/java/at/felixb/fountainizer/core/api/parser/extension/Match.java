package at.felixb.fountainizer.core.api.parser.extension;

/**
 * What a {@link LineRule} found: the line is of {@link #type()}, and its first {@link #markerLength()} characters are
 * the marker of the type (such as {@code SOUND:}), which is printed only if the type says so. A rule gets one from
 * {@link LineContext#match}.
 */
public interface Match {

    /** One of the types its extension has. */
    CustomLineType type();

    /** The length of the marker at the start of the line's text; 0 without one. */
    int markerLength();
}
