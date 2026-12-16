package at.felixb.fountainizer.core.api.parser.extension;

import at.felixb.fountainizer.core.api.parser.Line;

/**
 * The few changes a {@link ResultProcessor} may make to a result. They keep the result
 * consistent: lines change only between action and the types of the extension, which both end a block of dialogue,
 * so no other line changes its meaning; and the text of character names and scene headings stays as it is, since
 * the lists of characters and scenes hold it too. Each change refuses with an {@link IllegalArgumentException} what
 * would break that, and lines of another result.
 */
public interface ResultEditor {

    /**
     * Makes a line of action, or of a type of the extension, a line of {@code type}, whose first {@code markerLength}
     * characters are its marker: its text is printed as that type says, without its marker unless the type prints
     * it. The counts of the result follow.
     *
     * @throws IllegalArgumentException if the line is of another type, the type is not one of the extension, or the
     *                                  marker is negative or longer than the line
     */
    void retype(Line line, CustomLineType type, int markerLength);

    /**
     * Makes a line of a type of an extension a line of action again, with its text as it was written. The counts of
     * the result follow.
     *
     * @throws IllegalArgumentException if the line is not of a type of an extension
     */
    void retypeAsAction(Line line);

    /**
     * Gives a line another text, printed as it is, with its emphasis and markup. Not for character names, scene
     * headings, empty lines, page breaks and lines of comments.
     *
     * @throws IllegalArgumentException if the line is one of those
     */
    void setText(Line line, String text);

    /**
     * Puts {@code value} into the result, under {@code key} in {@code MetaData.getExtras()}. The value should not
     * change afterwards, as the result is read on several threads.
     *
     * @throws IllegalArgumentException if {@code key} does not start with the id of the extension and a dot
     */
    void putExtra(String key, Object value);
}
