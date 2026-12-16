package at.felixb.fountainizer.core.api.printer.page;

import at.felixb.fountainizer.core.api.types.TextEmphasis;

import java.util.Set;

/**
 * A text in a row of an added page. It stands in one column or across several next to each other, including the
 * space between them. A text too long for that width is wrapped between words, a word too long for a line is broken
 * in it, and {@code \n} starts a new line.
 */
public interface Cell {

    /** The text, without markup; empty for none. */
    String text();

    /** The column the cell starts in, counted from 0. */
    int column();

    /** How many columns the cell stands across, at least 1. */
    int span();

    /** Where the lines of the text stand in the width of the cell. */
    Alignment alignment();

    /** How the text is emphasised; empty for plain text. */
    Set<TextEmphasis> emphasis();
}
