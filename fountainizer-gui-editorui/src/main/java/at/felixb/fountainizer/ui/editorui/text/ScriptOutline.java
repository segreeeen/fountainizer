package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The scenes, the characters and the sections of a parsed script, for the script details: the scenes from the
 * lines that are scene headings, the characters from the parser's metadata with the lines of their takes, the
 * sections from the section lines.
 *
 * @param scenes     in their order in the script
 * @param characters in the order of the parser; the list sorts them ({@link CharacterSort})
 * @param sections   the sections that are in no other, in their order in the script, with theirs inside
 */
public record ScriptOutline(List<Scene> scenes, List<Character> characters, List<Section> sections) {

    public static final ScriptOutline EMPTY = new ScriptOutline(List.of(), List.of(), List.of());

    /**
     * A section: {@code # Act 1} is one of level 1, {@code ## Arrival} after it one of level 2 inside it. A section
     * holds the sections of higher levels that follow it, up to the next one of its own level or lower.
     *
     * @param line     of the section, from 0
     * @param level    how many {@code #} it starts with
     * @param title    as written, without the {@code #}
     * @param synopsis the synopses ({@code = ...}) right after the section, one per line, without the {@code =};
     *                 empty without one
     * @param sections the sections inside it, in their order in the script
     */
    public record Section(int line, int level, String title, String synopsis, List<Section> sections) {
    }

    /**
     * A scene.
     *
     * @param number      1 to n, in the order of the script
     * @param line        of its heading, from 0
     * @param heading     as written, without the dot of a forced heading and without its scene number
     * @param characters  who speaks in it, in the order they first speak
     * @param sceneNumber as the script shows it: written at the end of the heading, or else its place among the
     *                    scenes, counted from 1 without regard to written numbers
     * @param written     whether {@code sceneNumber} is written in the script
     */
    public record Scene(int number, int line, String heading, List<SceneCharacter> characters, String sceneNumber,
                        boolean written) {
    }

    /**
     * A character that speaks in a scene.
     *
     * @param key       the parser's name of it, as {@link Character#key()}
     * @param name      as first written in the script
     * @param takeLines the lines of its takes in the scene, from 0, in their order
     */
    public record SceneCharacter(String key, String name, List<Integer> takeLines) {

        /** How many takes it has in the scene. */
        public int takes() {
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
    public record Character(String key, String name, int takes, int firstTake, int lastTake, List<Integer> takeLines) {
    }

    /** The two orders of the list of characters. */
    public enum CharacterSort {
        /** The most takes first; equal ones by name. */
        TAKES,
        /** By name. */
        NAME;

        public Comparator<Character> comparator() {
            Comparator<Character> byName = Comparator.comparing(character -> character.name().toLowerCase(Locale.ROOT));
            return this == NAME ? byName
                    : Comparator.comparingInt(Character::takes).reversed().thenComparing(byName);
        }
    }

    public static ScriptOutline of(ParserResult parsed) {
        Map<String, String> names = parsed.metaData().getCharacters().stream()
                .collect(Collectors.toMap(CharacterInfo::getName, CharacterInfo::getDisplayName,
                        (first, second) -> first));
        List<Scene> scenes = new ArrayList<>();
        Map<String, List<Integer>> takeLines = new LinkedHashMap<>();
        Line heading = null;
        Map<String, List<Integer>> inScene = new LinkedHashMap<>(); // lines of the takes in the scene so far
        // a loop: it carries the scene so far from line to line
        for (Line line : parsed.content()) {
            if (line.getLineType() == LineType.HEADING) {
                addScene(scenes, heading, inScene, names);
                heading = line;
                inScene.clear();
            } else if (line.getLineType() == LineType.CHARACTER) {
                Stream.of(line.getText().split("\\+")) // "ALICE + BOB": a take of both
                        .map(speaker -> parsed.metaData().resolveCharacterAbbreviation(withoutExtension(speaker)))
                        .filter(Objects::nonNull)
                        .forEach(key -> {
                            takeLines.computeIfAbsent(key, k -> new ArrayList<>()).add(line.getLineNr());
                            inScene.computeIfAbsent(key, k -> new ArrayList<>()).add(line.getLineNr());
                        });
            }
        }
        addScene(scenes, heading, inScene, names);
        List<Section> sections = sections(parsed);
        List<Character> characters = parsed.metaData().getCharacters().stream()
                .map(info -> new Character(info.getName(), info.getDisplayName(), info.getTakes(),
                        Optional.ofNullable(info.getFirstTake()).orElse(0),
                        Optional.ofNullable(info.getLastTake()).orElse(0),
                        List.copyOf(takeLines.getOrDefault(info.getName(), List.of()))))
                .toList();
        return new ScriptOutline(List.copyOf(scenes), characters, sections);
    }

    /** The section tree of the script, built while the section lines are read in order. */
    private static List<Section> sections(ParserResult parsed) {
        List<SectionBuilder> top = new ArrayList<>();
        Deque<SectionBuilder> open = new ArrayDeque<>(); // the section read last, and those it is in
        SectionBuilder last = null; // the section whose synopses may still follow
        for (Line line : parsed.content()) { // a loop: it carries the open sections from line to line
            LineType type = line.getLineType();
            if (type == LineType.SECTION) {
                while (!open.isEmpty() && open.peek().level >= line.getSectionLevel()) {
                    open.pop();
                }
                last = new SectionBuilder(line.getLineNr(), line.getSectionLevel(), line.getText().strip());
                (open.isEmpty() ? top : open.peek().sections).add(last);
                open.push(last);
            } else if (type == LineType.SYNOPSIS && last != null) {
                last.synopses.add(line.getText().strip());
            } else if (type != LineType.EMPTY) {
                last = null;
            }
        }
        return top.stream().map(SectionBuilder::build).toList();
    }

    /** A section while the script is read. */
    private static final class SectionBuilder {

        private final int line;
        private final int level;
        private final String title;
        private final List<String> synopses = new ArrayList<>();
        private final List<SectionBuilder> sections = new ArrayList<>();

        SectionBuilder(int line, int level, String title) {
            this.line = line;
            this.level = level;
            this.title = title;
        }

        Section build() {
            return new Section(line, level, title, String.join("\n", synopses),
                    sections.stream().map(SectionBuilder::build).toList());
        }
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
                List.copyOf(characters), heading.getNumber().orElseThrow(), heading.getSceneNumber().isPresent()));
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
