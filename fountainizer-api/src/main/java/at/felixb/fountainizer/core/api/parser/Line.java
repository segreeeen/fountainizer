package at.felixb.fountainizer.core.api.parser;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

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

    /**
     * For a scene heading, the number written at its end in the script ({@code INT. HOUSE - DAY #12A#} has
     * {@code 12A}); the text of the line is the heading without it. Empty for other lines and for headings without
     * a number of their own.
     */
    default Optional<String> getSceneNumber() {
        return Optional.empty();
    }

    /** For a line of {@link LineType#CUSTOM}, its type; empty for all built-in types. */
    default Optional<CustomLineType> getCustomType() {
        return Optional.empty();
    }
}
