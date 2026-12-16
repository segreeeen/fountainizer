package at.felixb.fountainizer.core.api.parser;

/** A character of a script, as the parser found it: its names, its takes and what the script notes about it. */
public interface CharacterInfo {
    /** How many times the character speaks. */
    int getTakes();

    /** Normalized name (lowercase, without extension): identifies the character, e.g. for sorting. */
    String getName();

    /**
     * The name as first written in the script, for printing: "McCLANE" for "@McCLANE", "ROBERT" for
     * "ROBERT = ROB".
     */
    String getDisplayName();

    /**
     * The gender as noted in the script's block of characters ({@code male}, {@code female}, {@code diverse},
     * {@code unknown} or own words); empty if not noted.
     */
    String getGenderText();

    /** The traits noted in the script's block of characters; empty if none. */
    String getTraits();

    /** The background noted in the script's block of characters, maybe several lines; empty if none. */
    String getBackground();

    /** The number of the first take of the character. */
    Integer getFirstTake();

    /** The number of the last take of the character. */
    Integer getLastTake();

}
