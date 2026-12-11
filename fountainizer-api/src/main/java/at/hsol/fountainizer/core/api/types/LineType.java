package at.hsol.fountainizer.core.api.types;

/**
 * @author Felix Batusic
 */
public enum LineType {
    // @formatter:off
    HEADING(true, false, false),
    // printed as written: "@McCLANE" keeps its mixed case, extensions like "(on the radio)" may be lowercase
    CHARACTER(false, false, false),
    DIALOGUE(false, false, false),
    PARENTHETICAL(false, false, false),
    TRANSITION(false, false, false),
    ACTION(false, false, false),
    LYRICS(false, true, false),
    CENTERED(false, true, false),
    PAGEBREAK(false, false, false),
    LINENUMBER(false, false, false),
    EMPTY(false, false, false),
    /** A line that contained only comments (boneyard). Not printed, and invisible to its neighbors. */
    COMMENT(false, false, false),
    TITLEPAGE(false, false, false),

    TITLEPAGE_TITLE(false, false, false),
    TITLEPAGE_CENTERED(false, true, false),
    TITLEPAGE_LEFT(false, false, false),
    TITLEPAGE_RIGHT(false, false, false),
    /**
     * A line of a type an extension adds (plugin spec, 13.2); which one, {@code Line.getCustomType()} tells. Its text
     * is already printed as that type says (capitals, emphasis, marker); never without extensions.
     */
    CUSTOM(false, false, false);
    // @formatter:on

    private final boolean uppercase;
    private final boolean centered;
    private final boolean underlined;

    LineType(boolean uppercase, boolean centered, boolean underlined) {
        this.uppercase = uppercase;
        this.centered = centered;
        this.underlined = underlined;
    }


    public boolean isUppercase() {
        return uppercase;
    }


    public boolean isCentered() {
        return centered;
    }


    public boolean isUnderlined() {
        return underlined;
    }


}
