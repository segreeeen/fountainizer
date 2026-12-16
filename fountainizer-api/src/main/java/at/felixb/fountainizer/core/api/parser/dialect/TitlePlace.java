package at.felixb.fountainizer.core.api.parser.dialect;

import at.felixb.fountainizer.core.api.types.LineType;

/**
 * Where the entries of a key of the title page are printed, and in which order within that place: a lower rank comes
 * first, and keys of the same rank keep the order of the script.
 */
public interface TitlePlace {

    /**
     * The place: one of {@link LineType#TITLEPAGE_TITLE}, {@link LineType#TITLEPAGE_CENTERED},
     * {@link LineType#TITLEPAGE_LEFT} and {@link LineType#TITLEPAGE_RIGHT}, or {@link LineType#TITLEPAGE} for a key
     * that belongs to the title page but is not printed; the parser refuses any other.
     */
    LineType place();

    /** The order within the place; the keys of parser extensions come after every rank below 100. */
    int rank();
}
