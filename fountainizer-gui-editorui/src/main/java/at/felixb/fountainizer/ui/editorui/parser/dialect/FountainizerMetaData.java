package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;

/**
 * The metadata of a script in the Fountainizer dialect: the lines of the body counted by their type, the characters
 * in the order of the script's options, and the notes. Extras are what parser extensions put into a result; the
 * dialect has none.
 */
final class FountainizerMetaData implements MetaData {

    private final Map<LineType, Integer> counts = new EnumMap<>(LineType.class);
    /** The lines of each type of an extension, by its id. */
    private final Map<String, Integer> customCounts = new TreeMap<>();
    private final int characterLines;
    private final List<FountainizerCharacter> characters;
    private final Characters register;
    private final List<? extends Note> notes;

    /**
     * Counts the lines of the body of {@code content}; notes are not counted, a type the counts do not name counts
     * as action.
     */
    FountainizerMetaData(Content content, Characters register, List<FountainizerCharacter> characters,
            List<? extends Note> notes) {
        for (int i = 0; i < content.getLineCount(); i++) {
            Line line = content.get(i);
            LineType type = line.getLineType();
            if (type == LineType.COMMENT) {
                continue;
            }
            if (type == LineType.CUSTOM) {
                line.getCustomType().ifPresent(custom -> customCounts.merge(custom.id(), 1, Integer::sum));
            } else {
                counts.merge(counted(type), 1, Integer::sum);
            }
        }
        this.characterLines = register.takes();
        this.register = register;
        this.characters = List.copyOf(characters);
        this.notes = List.copyOf(notes);
    }

    /** The type a line of {@code type} is counted as. */
    private static LineType counted(LineType type) {
        return switch (type) {
            case HEADING, PARENTHETICAL, LYRICS, CENTERED, TRANSITION, CHARACTER, DIALOGUE, EMPTY -> type;
            default -> LineType.ACTION;
        };
    }

    private int count(LineType type) {
        return counts.getOrDefault(type, 0);
    }

    @Override
    public int getCharacterLines() {
        return characterLines;
    }

    @Override
    public int getHeading() {
        return count(LineType.HEADING);
    }

    @Override
    public int getDialogue() {
        return count(LineType.DIALOGUE);
    }

    @Override
    public int getParenthetical() {
        return count(LineType.PARENTHETICAL);
    }

    @Override
    public int getTransition() {
        return count(LineType.TRANSITION);
    }

    @Override
    public int getAction() {
        return count(LineType.ACTION);
    }

    @Override
    public int getLyrics() {
        return count(LineType.LYRICS);
    }

    @Override
    public int getCentered() {
        return count(LineType.CENTERED);
    }

    @Override
    public int getEmpty() {
        return count(LineType.EMPTY);
    }

    @Override
    public List<? extends CharacterInfo> getCharacters() {
        return characters;
    }

    @Override
    public String resolveCharacterAbbreviation(String text) {
        return register.resolve(text);
    }

    @Override
    public List<? extends Note> getNotes() {
        return notes;
    }

    @Override
    public Map<String, Integer> getCustomCounts() {
        return Collections.unmodifiableMap(customCounts);
    }

    @Override
    public Map<String, Object> getExtras() {
        return Map.of();
    }
}
