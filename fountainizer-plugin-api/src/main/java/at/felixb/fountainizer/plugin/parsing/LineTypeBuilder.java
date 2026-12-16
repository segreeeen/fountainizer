package at.felixb.fountainizer.plugin.parsing;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.PageLayout;

/**
 * Builds a type of line of a parser extension; a plugin gets one from {@link Parsing#lineType(String, String)}.
 * Without a builder method, the type is spaced as action, printed as written, and its marker is not printed. Two
 * types built with the same values are the same.
 */
public interface LineTypeBuilder {

    /**
     * Its spacing on the page, in points, as a default the user may change.
     *
     * @param left      the indent from the left edge of the text column
     * @param right     the indent from the right edge of the text column
     * @param before    the space before a line of it, besides the empty lines of the script
     * @param after     the space after a line of it
     * @param alignment where its lines stand between the indents
     */
    LineTypeBuilder spacing(float left, float right, float before, float after, PageLayout.Alignment alignment);

    /** Its text is printed in capitals. */
    LineTypeBuilder uppercase();

    /** Its text is printed bold. */
    LineTypeBuilder bold();

    /** Its text is printed italic. */
    LineTypeBuilder italic();

    /** Its text is printed underlined. */
    LineTypeBuilder underlined();

    /** The marker at the start of its lines (such as {@code SOUND:}) is printed. */
    LineTypeBuilder printMarker();

    /**
     * The type.
     *
     * @throws IllegalArgumentException if its id has other characters than lower-case letters, digits, dots and
     *                                  hyphens, or its name is blank
     */
    CustomLineType build();
}
