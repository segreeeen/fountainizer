package at.hsol.fountainizer.core.api.parser;

import java.util.List;
import java.util.Map;

public interface MetaData {
    /** @deprecated same as {@link #getCharacters()}; use that. */
    @Deprecated
    default List<? extends CharacterInfo> getCharacterStats() {
        return getCharacters();
    }

    int getCharacterLines();

    int getHeading();

    int getDialogue();

    int getParenthetical();

    int getTransition();

    int getAction();

    int getLyrics();

    int getCentered();

    /** Number of empty lines in the body. */
    int getEmpty();

    /** @deprecated misspelled; use {@link #getEmpty()}. */
    @Deprecated
    default int getEmtpy() {
        return getEmpty();
    }

    List<? extends CharacterInfo> getCharacters();

    String resolveCharacterAbbreviation(String text);

    /**
     * The notes ({@code [[ … ]]}) in the body of the script, in their order; not those on the title page. Boneyard
     * ({@code /* … *}{@code /}) is not a note.
     */
    default List<? extends Note> getNotes() {
        return List.of();
    }

    /**
     * The number of lines of each type of an extension (plugin spec, 13.2), by the id of the type; only types that
     * have lines, empty without extensions. Lines of these types are not counted as action.
     */
    default Map<String, Integer> getCustomCounts() {
        return Map.of();
    }

    /**
     * What extensions put into the result while working on it (plugin spec, 13.5), by key; each key starts with the
     * id of its extension. Empty without extensions.
     */
    default Map<String, Object> getExtras() {
        return Map.of();
    }
}
