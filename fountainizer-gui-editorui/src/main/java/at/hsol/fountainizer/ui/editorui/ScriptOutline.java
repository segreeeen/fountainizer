package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * The scenes and the characters of a parsed script, for the script details (spec, 4.25, 4.26): the scenes from the
 * lines that are scene headings, the characters from the parser's metadata with the lines of their takes.
 *
 * @param scenes     in their order in the script
 * @param characters in the order of the parser; the list sorts them ({@link CharacterSort})
 */
record ScriptOutline(List<Scene> scenes, List<Character> characters) {

    static final ScriptOutline EMPTY = new ScriptOutline(List.of(), List.of());

    /**
     * A scene.
     *
     * @param number  1 to n, in the order of the script
     * @param line    of its heading, from 0
     * @param heading as written, without the dot of a forced heading
     */
    record Scene(int number, int line, String heading) {
    }

    /**
     * A character.
     *
     * @param key       the parser's name of it (normalized), the same for every take
     * @param name      as first written in the script
     * @param takes     how many takes it has
     * @param firstTake number of its first take; 0 without takes
     * @param lastTake  number of its last take; 0 without takes
     * @param takeLines the lines of its takes, from 0, in their order
     */
    record Character(String key, String name, int takes, int firstTake, int lastTake, List<Integer> takeLines) {
    }

    /** The two orders of the list of characters (spec, 4.26). */
    enum CharacterSort {
        /** The most takes first; equal ones by name. */
        TAKES,
        /** By name. */
        NAME;

        Comparator<Character> comparator() {
            Comparator<Character> byName = Comparator.comparing(character -> character.name().toLowerCase(Locale.ROOT));
            return this == NAME ? byName
                    : Comparator.comparingInt(Character::takes).reversed().thenComparing(byName);
        }
    }

    static ScriptOutline of(ParserResult parsed) {
        List<Scene> scenes = new ArrayList<>();
        Map<String, List<Integer>> takeLines = new LinkedHashMap<>();
        for (Line line : parsed.content()) {
            if (line.getLineType() == LineType.HEADING) {
                scenes.add(new Scene(scenes.size() + 1, line.getLineNr(), heading(line.getText())));
            } else if (line.getLineType() == LineType.CHARACTER) {
                for (String speaker : line.getText().split("\\+")) { // "ALICE + BOB": a take of both
                    String key = parsed.metaData().resolveCharacterAbbreviation(withoutExtension(speaker));
                    if (key != null) {
                        takeLines.computeIfAbsent(key, k -> new ArrayList<>()).add(line.getLineNr());
                    }
                }
            }
        }
        List<Character> characters = new ArrayList<>();
        for (CharacterInfo info : parsed.metaData().getCharacters()) {
            characters.add(new Character(info.getName(), info.getDisplayName(), info.getTakes(),
                    info.getFirstTake() == null ? 0 : info.getFirstTake(),
                    info.getLastTake() == null ? 0 : info.getLastTake(),
                    List.copyOf(takeLines.getOrDefault(info.getName(), List.of()))));
        }
        return new ScriptOutline(List.copyOf(scenes), List.copyOf(characters));
    }

    private static String heading(String text) {
        String heading = text.strip();
        return heading.startsWith(".") && !heading.startsWith("..") ? heading.substring(1).strip() : heading;
    }

    private static String withoutExtension(String speaker) {
        int extension = speaker.indexOf('(');
        return (extension > -1 ? speaker.substring(0, extension) : speaker).strip();
    }
}
