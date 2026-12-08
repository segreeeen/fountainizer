package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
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
     * @param heading    as written, without the dot of a forced heading
     * @param characters who speaks in it, in the order they first speak
     */
    record Scene(int number, int line, String heading, List<SceneCharacter> characters) {
    }

    /**
     * A character that speaks in a scene.
     *
     * @param key       the parser's name of it, as {@link Character#key()}
     * @param name      as first written in the script
     * @param takeLines the lines of its takes in the scene, from 0, in their order
     */
    record SceneCharacter(String key, String name, List<Integer> takeLines) {

        /** How many takes it has in the scene. */
        int takes() {
            return takeLines.size();
        }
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
        Map<String, String> names = new HashMap<>();
        for (CharacterInfo info : parsed.metaData().getCharacters()) {
            names.put(info.getName(), info.getDisplayName());
        }
        List<Scene> scenes = new ArrayList<>();
        Map<String, List<Integer>> takeLines = new LinkedHashMap<>();
        Line heading = null;
        Map<String, List<Integer>> inScene = new LinkedHashMap<>(); // lines of the takes in the scene so far
        for (Line line : parsed.content()) {
            if (line.getLineType() == LineType.HEADING) {
                addScene(scenes, heading, inScene, names);
                heading = line;
                inScene.clear();
            } else if (line.getLineType() == LineType.CHARACTER) {
                for (String speaker : line.getText().split("\\+")) { // "ALICE + BOB": a take of both
                    String key = parsed.metaData().resolveCharacterAbbreviation(withoutExtension(speaker));
                    if (key != null) {
                        takeLines.computeIfAbsent(key, k -> new ArrayList<>()).add(line.getLineNr());
                        inScene.computeIfAbsent(key, k -> new ArrayList<>()).add(line.getLineNr());
                    }
                }
            }
        }
        addScene(scenes, heading, inScene, names);
        List<Character> characters = new ArrayList<>();
        for (CharacterInfo info : parsed.metaData().getCharacters()) {
            characters.add(new Character(info.getName(), info.getDisplayName(), info.getTakes(),
                    info.getFirstTake() == null ? 0 : info.getFirstTake(),
                    info.getLastTake() == null ? 0 : info.getLastTake(),
                    List.copyOf(takeLines.getOrDefault(info.getName(), List.of()))));
        }
        return new ScriptOutline(List.copyOf(scenes), List.copyOf(characters));
    }

    /** Adds the scene of {@code heading} with who speaks in it; nothing before the first heading. */
    private static void addScene(List<Scene> scenes, Line heading, Map<String, List<Integer>> inScene,
                                 Map<String, String> names) {
        if (heading == null) {
            return;
        }
        List<SceneCharacter> characters = new ArrayList<>();
        inScene.forEach((key, lines) -> characters.add(
                new SceneCharacter(key, names.getOrDefault(key, key), List.copyOf(lines))));
        scenes.add(new Scene(scenes.size() + 1, heading.getLineNr(), heading(heading.getText()),
                List.copyOf(characters)));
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
