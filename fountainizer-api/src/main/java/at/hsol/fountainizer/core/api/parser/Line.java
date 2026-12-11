package at.hsol.fountainizer.core.api.parser;

import at.hsol.fountainizer.core.api.parser.extension.CustomLineType;
import at.hsol.fountainizer.core.api.types.HeadingType;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Optional;

/**
 * @author Felix Batusic
 */
public interface Line {

    LineType getLineType();

    HeadingType getHeadingType();

    int getLineNr();

    boolean emptyText();

    boolean isDualDialogue();

    /**
     * A number for the line's type: for character lines the number of their take; for title page lines the number
     * of the entry (key) they belong to, counted per place on the page (the lines of one key share it).
     */
    int getLineTypeNumber();

    String getText();

    Line getPrev();

    Line getNext();

    boolean hasNext();

    boolean hasPrev();

    StylizedText getRichString();

    /** For a line of {@link LineType#CUSTOM}, its type (plugin spec, 13.2); empty for all built-in types. */
    default Optional<CustomLineType> getCustomType() {
        return Optional.empty();
    }
}
