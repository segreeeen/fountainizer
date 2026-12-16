package at.felixb.fountainizer.core.api.parser.dialect;

/** The one change a session may make on a line while it is read: the text of a character line. */
public interface CharacterEdit {

    /**
     * Gives the line {@code text}, such as the full name for an abbreviation: "ROB" becomes "ROBERT".
     *
     * @throws IllegalStateException if the line is not a character line
     */
    void setText(String text);
}
