package at.hsol.fountainizer.core.api.parser;

import java.util.List;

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
}
