package at.felixb.fountainizer.core.api.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Line;

/** Sets the numbers of the lines of the body: the take numbers once the body is read, the others at the end. */
public interface Numbering {

    /**
     * Gives a character line its take number ({@link Line#getLineTypeNumber()}).
     *
     * @throws IllegalArgumentException if {@code line} is not a character line of this result
     */
    void setTakeNumber(Line line, int take);

    /**
     * Gives a line the number printed beside it ({@link Line#getNumber()}).
     *
     * @throws IllegalArgumentException if {@code line} is not a line of this result of a kind that is numbered:
     *                                  heading, character, action, transition, centered text or lyrics
     */
    void setNumber(Line line, String number);
}
