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
     * The text of the line as it is printed, as plain text: without the markup of emphasis and without notes and
     * other hidden parts. Empty for a line without text.
     */
    String getPlainText();

    /**
     * For a scene heading, the number written at its end in the script ({@code INT. HOUSE - DAY #12A#} has
     * {@code 12A}); the text of the line is the heading without it. Empty for other lines and for headings without
     * a number of their own.
     */
    Optional<String> getSceneNumber();

    /** For a section, how many {@code #} it starts with: 1 for {@code # Act 1}, 2 for {@code ## Arrival}; else 0. */
    int getSectionLevel();

    /**
     * The number the parser counted for the line: the take number of a character line; the number of a scene
     * heading; for the first line of a paragraph of action,
     * transition, centered text or lyrics outside dialogue, the count of the paragraphs of its type. Every type counts
     * on its own. Empty for all other lines. Whether a number is printed is the printer's choice.
     */
    Optional<String> getNumber();

    /** For a line of {@link LineType#CUSTOM}, its type; empty for all built-in types. */
    Optional<CustomLineType> getCustomType();
}
