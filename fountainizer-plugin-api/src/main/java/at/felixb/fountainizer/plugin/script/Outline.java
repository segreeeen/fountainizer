package at.felixb.fountainizer.plugin.script;

import java.util.List;

/**
 * The scenes and the characters of a script as finished data, as the script details show them. Lines count from 0
 * and are those of the text the outline was made of.
 *
 * @param scenes     in their order in the script
 * @param characters in the order the parser gives them: by name, or by takes if the options of the script say so
 */
public record Outline(List<Scene> scenes, List<CharacterEntry> characters) {

    /** The outline of a script that has not been parsed yet: no scenes, no characters. */
    public static final Outline EMPTY = new Outline(List.of(), List.of());

    /** Copies the lists, so the outline does not change afterwards. */
    public Outline {
        scenes = List.copyOf(scenes);
        characters = List.copyOf(characters);
    }

    /**
     * A scene.
     *
     * @param number      1 to n, in the order of the script
     * @param line        the line of its heading
     * @param heading     the heading as written, without the dot of a forced heading and without its scene number
     * @param characters  the names of who speaks in it, as first written, in the order they first speak
     * @param sceneNumber the number of the scene as the script shows it: the one written at the end of its heading
     *                    ({@code #12A#} gives {@code 12A}), or else its place among the scenes, counted from 1
     *                    without regard to written numbers (the same as {@code number})
     * @param written     whether {@code sceneNumber} is written in the script
     */
    public record Scene(int number, int line, String heading, List<String> characters, String sceneNumber,
                        boolean written) {

        /** Copies the list, so the scene does not change afterwards. */
        public Scene {
            characters = List.copyOf(characters);
        }

        /** A scene without a number of its own: its scene number is {@code number}. */
        public Scene(int number, int line, String heading, List<String> characters) {
            this(number, line, heading, characters, Integer.toString(number), false);
        }
    }

    /**
     * A character that speaks in the script.
     *
     * @param name      as first written in the script
     * @param takeLines the lines of its takes, in their order
     */
    public record CharacterEntry(String name, List<Integer> takeLines) {

        /** Copies the list, so the entry does not change afterwards. */
        public CharacterEntry {
            takeLines = List.copyOf(takeLines);
        }

        /** How many takes it has. */
        public int takes() {
            return takeLines.size();
        }
    }
}
