package at.hsol.fountainizer.core.api.parser;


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

    Integer getFirstTake();

    Integer getLastTake();

}
