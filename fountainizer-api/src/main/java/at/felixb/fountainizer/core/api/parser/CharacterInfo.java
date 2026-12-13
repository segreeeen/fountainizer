package at.felixb.fountainizer.core.api.parser;


public interface CharacterInfo {
    int getGender();

    boolean isEmpty();

    int getAge();

    int getTakes();

    /** Normalized name (lowercase, without extension): identifies the character, e.g. for sorting. */
    String getName();

    /**
     * The name as first written in the script, for printing: "McCLANE" for "@McCLANE", "ROBERT" for
     * "ROBERT = ROB". Defaults to {@link #getName()}.
     */
    default String getDisplayName() {
        return getName();
    }

    /**
     * The gender as noted in the script's block of characters ({@code male}, {@code female}, {@code diverse},
     * {@code unknown} or own words); empty if not noted.
     */
    default String getGenderText() {
        return "";
    }

    /** The traits noted in the script's block of characters; empty if none. */
    default String getTraits() {
        return "";
    }

    /** The background noted in the script's block of characters, maybe several lines; empty if none. */
    default String getBackground() {
        return "";
    }

    Integer getFirstTake();

    Integer getLastTake();

}
