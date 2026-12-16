package at.felixb.fountainizer.core.api.parser.extension;

import at.felixb.fountainizer.core.api.types.PageLayout.Spacing;

import java.util.Optional;

/**
 * A type of line an extension adds to Fountain, such as the sound effects of a radio play:
 * {@code SOUND: A door creaks}. A line of it has the type {@code LineType.CUSTOM} in the result, and this type in
 * {@code Line.getCustomType()}. How it is printed is part of it.
 * <p>
 * Two types are the same if their values are; an implementation has to implement {@code equals} and
 * {@code hashCode} that way. A parser refuses a type whose id has other characters than lower-case letters, digits,
 * dots and hyphens, or whose name is blank.
 */
public interface CustomLineType {

    /**
     * Who it is: the id of its extension, a dot and a name, such as {@code at.example.radio.sound}; lower-case
     * letters, digits, dots and hyphens.
     */
    String id();

    /** What the user sees, such as in the settings and in the search for elements. */
    String name();

    /** Its spacing on the page, as a default the user may change; empty: as action. */
    Optional<Spacing> spacing();

    /** Whether its text is printed in capitals. */
    boolean uppercase();

    /** Whether its text is printed bold. */
    boolean bold();

    /** Whether its text is printed italic. */
    boolean italic();

    /** Whether its text is printed underlined. */
    boolean underlined();

    /** Whether the marker at the start of its lines (such as {@code SOUND:}) is printed. */
    boolean printMarker();
}
