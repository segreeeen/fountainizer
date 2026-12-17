package at.felixb.fountainizer.core.api.types;

/** The types of lines of a script. */
public enum LineType {
    HEADING,
    /** The name over a dialogue, printed as written: "@McCLANE" keeps its mixed case. */
    CHARACTER,
    DIALOGUE,
    PARENTHETICAL,
    TRANSITION,
    ACTION,
    LYRICS,
    CENTERED,
    PAGEBREAK,
    LINENUMBER,
    EMPTY,
    /** A line that contained only comments (boneyard). Not printed, and invisible to its neighbors. */
    COMMENT,
    /**
     * A section of the script, a line that starts with one or more {@code #} ({@code # Act 1}, {@code ## Arrival}).
     * Its text is the title without the {@code #}; how many there were, {@code Line.getSectionLevel()} tells. Not
     * printed: sections help to find one's way in the script.
     */
    SECTION,
    /**
     * A synopsis, a line that starts with {@code =} ({@code = Jim comes home.}): what a section or a scene is about.
     * Its text is without the {@code =}. Not printed.
     */
    SYNOPSIS,
    TITLEPAGE,

    TITLEPAGE_TITLE,
    TITLEPAGE_CENTERED,
    TITLEPAGE_LEFT,
    TITLEPAGE_RIGHT,
    /**
     * A line of a type an extension adds; which one, {@code Line.getCustomType()} tells. Its text is already printed
     * as that type says (capitals, emphasis, marker); never without extensions.
     */
    CUSTOM
}
