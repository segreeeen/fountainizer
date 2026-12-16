package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.types.CharacterDetails;

import java.util.LinkedHashSet;
import java.util.Set;

/** A character of a script as the Fountainizer dialect finds it: its names, its takes and what is noted about it. */
final class FountainizerCharacter implements CharacterInfo {

    /** In small letters, without emphasis: how the character is found. */
    private final String name;
    /** As first written in the script ("McCLANE"), without extension. */
    private final String displayName;
    /** The abbreviations its definitions give it, in small letters. */
    private final Set<String> abbreviations = new LinkedHashSet<>();
    private int takes;
    private Integer firstTake;
    private Integer lastTake;
    /** From the block at the end of the script, or null. */
    private CharacterDetails details;

    FountainizerCharacter(String name, String displayName) {
        this.name = name;
        this.displayName = displayName;
    }

    @Override
    public String getName() {
        return name;
    }

    @Override
    public String getDisplayName() {
        return displayName;
    }

    @Override
    public int getTakes() {
        return takes;
    }

    @Override
    public Integer getFirstTake() {
        return firstTake;
    }

    @Override
    public Integer getLastTake() {
        return lastTake;
    }

    @Override
    public String getGenderText() {
        return details == null ? "" : details.gender();
    }

    @Override
    public String getTraits() {
        return details == null ? "" : details.traits();
    }

    @Override
    public String getBackground() {
        return details == null ? "" : details.background();
    }

    Set<String> abbreviations() {
        return abbreviations;
    }

    /** Counts a take with the number {@code take}: the first one is the first take, every one the last so far. */
    void speaks(int take) {
        takes++;
        if (firstTake == null) {
            firstTake = take;
        }
        lastTake = take;
    }

    void setDetails(CharacterDetails details) {
        this.details = details;
    }
}
