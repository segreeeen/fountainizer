package at.felixb.fountainizer.core.api.parser;

import java.util.List;
import java.util.Map;

public interface MetaData {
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

    List<? extends CharacterInfo> getCharacters();

    String resolveCharacterAbbreviation(String text);

    /**
     * The notes ({@code [[ … ]]}) in the body of the script, in their order; not those on the title page. Boneyard
     * ({@code /* … *}{@code /}) is not a note.
     */
    List<? extends Note> getNotes();

    /**
     * The number of lines of each type of an extension, by the id of the type; only types that
     * have lines, empty without extensions. Lines of these types are not counted as action.
     */
    Map<String, Integer> getCustomCounts();

    /**
     * What extensions put into the result while working on it, by key; each key starts with the
     * id of its extension. Empty without extensions.
     */
    Map<String, Object> getExtras();
}
