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
