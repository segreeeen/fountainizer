package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.types.CharacterDetails;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The block at the end of a script with what only Fountainizer needs: entries such as the options of the print and
 * the plugins the script uses, and what is noted about its characters. It is a boneyard, so Fountain does not print
 * it and other programs keep it.
 *
 * <pre>
 * /* Fountainizer
 * Options: no character page, characters by takes
 * Plugins: at.example.sounds
 *
 * Characters:
 *
 * EDWARD
 * Gender: male
 * Traits: storyteller, charming
 * Background:
 *    Grew up in Ashton.
 * Not a typo of: EDWINA
 * *&#47;
 * </pre>
 * <p>
 * The entries are written as on the title page ({@code Key: value}; a value of several lines starts on the next line,
 * every line indented by three spaces), characters an empty line apart. Entries this class does not know are kept as
 * they are. The block counts only at the very end of the script; elsewhere it is an ordinary boneyard. A block that
 * starts with {@code Fountainizer: Characters} holds only characters, as older versions wrote it.
 */
public final class FountainizerBlock {

    /** The first line of the block, after {@code /*}. */
    public static final String HEADER = "Fountainizer";
    /** The line before the characters, after the entries. */
    private static final String CHARACTERS = "Characters:";

    private static final String GENDER = "Gender";
    private static final String TRAITS = "Traits";
    private static final String BACKGROUND = "Background";
    /** Names, comma separated; several words, so not matched by {@link #KEY}. */
    private static final String NOT_TYPO_OF = "Not a typo of";
    private static final Pattern NOT_TYPO_OF_LINE = Pattern.compile(
            Pattern.quote(NOT_TYPO_OF) + ":[ \t]*(.*)", Pattern.CASE_INSENSITIVE);
    private static final String INDENT = "   ";
    /** The block and nothing but white space after it, at the end of the text; group 1: only characters. */
    private static final Pattern AT_END = Pattern.compile("(?:\\r?\\n)*/\\*[ \\t]*" + Pattern.quote(HEADER)
            + "([ \\t]*:[ \\t]*Characters)?[ \\t]*\\r?\\n((?:(?!\\*/)[\\s\\S])*)\\*/\\s*\\z");
    private static final Pattern KEY = Pattern.compile("([A-Za-z]+):[ \\t]*(.*)");
    /** An entry before the characters: its key may have several words. */
    private static final Pattern ENTRY = Pattern.compile("([A-Za-z][A-Za-z ]*?)[ \\t]*:[ \\t]*(.*)");

    private FountainizerBlock() {
    }

    /**
     * A script split into its text and what its block holds.
     *
     * @param script  the text without the block (and without the empty lines before it)
     * @param entries the entries before the characters, by their key as written, in the order of the block
     * @param details by the name of the character, upper case, in the order of the block
     */
    public record Split(String script, Map<String, String> entries, Map<String, CharacterNotes> details) {
    }

    /**
     * Takes the block from the end of {@code text}; without one, the text stays as it is and there are no entries
     * and no details.
     */
    public static Split split(String text) {
        Matcher matcher = AT_END.matcher(text);
        if (!matcher.find()) {
            return new Split(text, Map.of(), Map.of());
        }
        String script = text.substring(0, matcher.start());
        if (matcher.group(1) != null) {
            return new Split(script, Map.of(), read(matcher.group(2)));
        }
        List<String> lines = matcher.group(2).lines().toList();
        int characters = 0;
        while (characters < lines.size() && !lines.get(characters).strip().equalsIgnoreCase(CHARACTERS)) {
            characters++;
        }
        Map<String, String> entries = readEntries(lines.subList(0, characters));
        String rest = characters < lines.size()
                ? String.join("\n", lines.subList(characters + 1, lines.size())) : "";
        return new Split(script, entries, read(rest));
    }

    /**
     * {@code script} with the block of {@code entries} and {@code details} at its end; as it is if there are no
     * entries and no details (or only empty ones). Entries with an empty value are left out.
     */
    public static String join(String script, Map<String, String> entries,
            Collection<? extends CharacterDetails> details) {
        String block = write(entries, details);
        if (block.isEmpty()) {
            return script;
        }
        String end = script.isEmpty() || script.endsWith("\n") ? "\n" : "\n\n";
        return script + end + block;
    }

    /** The entries before the characters, each with the indented lines after it. */
    private static Map<String, String> readEntries(List<String> lines) {
        Map<String, String> entries = new LinkedHashMap<>();
        int i = 0;
        while (i < lines.size()) {
            Matcher entry = ENTRY.matcher(lines.get(i));
            i++;
            if (!entry.matches()) {
                continue; // an empty line, or one that is no entry
            }
            StringBuilder value = new StringBuilder(entry.group(2).strip());
            while (i < lines.size() && isIndented(lines.get(i))) {
                if (!value.isEmpty()) {
                    value.append('\n');
                }
                value.append(lines.get(i).strip());
                i++;
            }
            entries.put(entry.group(1), value.toString());
        }
        return entries;
    }

    /** The key under which {@code name} is kept: upper case, trimmed. */
    public static String key(String name) {
        return name.strip().toUpperCase(Locale.ROOT);
    }

    /** The entries of a block's content (what is between the header line and its end). */
    static Map<String, CharacterNotes> read(String content) {
        Map<String, CharacterNotes> details = new LinkedHashMap<>();
        List<String> lines = content.lines().toList();
        int i = 0;
        while (i < lines.size()) {
            String line = lines.get(i);
            if (line.isBlank()) {
                i++;
                continue;
            }
            String name = line.strip();
            String gender = "";
            String traits = "";
            String background = "";
            List<String> notTypoOf = new ArrayList<>();
            List<String> other = new ArrayList<>();
            i++;
            while (i < lines.size() && !lines.get(i).isBlank()) {
                String entry = lines.get(i);
                Matcher notTypo = NOT_TYPO_OF_LINE.matcher(entry);
                Matcher key = KEY.matcher(entry);
                i++;
                if (notTypo.matches()) {
                    notTypoOf.addAll(List.of(notTypo.group(1).split(",")));
                    continue;
                }
                if (!key.matches()) {
                    other.add(entry);
                    continue;
                }
                StringBuilder value = new StringBuilder(key.group(2).strip());
                // the lines that follow, indented, belong to the value; so does an empty line between them
                while (i < lines.size() && (isIndented(lines.get(i))
                        || lines.get(i).isBlank() && i + 1 < lines.size() && isIndented(lines.get(i + 1)))) {
                    if (!value.isEmpty()) {
                        value.append('\n');
                    }
                    value.append(lines.get(i).strip());
                    i++;
                }
                switch (key.group(1)) {
                    case GENDER -> gender = value.toString();
                    case TRAITS -> traits = value.toString();
                    case BACKGROUND -> background = value.toString();
                    default -> other.add(entry);
                }
            }
            details.put(key(name), new CharacterNotes(name, gender, traits, background, notTypoOf, other));
        }
        return details;
    }

    private static boolean isIndented(String line) {
        return line.startsWith(INDENT) || line.startsWith("\t");
    }

    /**
     * The block of {@code entries} and {@code details}, ending with a line break; empty if there are no entries with
     * a value and all details are empty.
     */
    public static String write(Map<String, String> entries, Collection<? extends CharacterDetails> details) {
        StringBuilder head = new StringBuilder();
        entries.forEach((key, value) -> appendValue(head, key, value, false));
        String characters = writeCharacters(details);
        if (head.isEmpty() && characters.isEmpty()) {
            return "";
        }
        StringBuilder block = new StringBuilder("/* ").append(HEADER).append('\n').append(head);
        if (!characters.isEmpty()) {
            if (!head.isEmpty()) {
                block.append('\n');
            }
            block.append(CHARACTERS).append('\n').append(characters);
        }
        return block.append("*/\n").toString();
    }

    /** The characters with their details, each after an empty line; empty if all are empty. */
    private static String writeCharacters(Collection<? extends CharacterDetails> details) {
        StringBuilder block = new StringBuilder();
        for (CharacterDetails written : details) {
            CharacterNotes character = CharacterNotes.of(written);
            if (character.isEmpty()) {
                continue;
            }
            block.append('\n').append(character.name()).append('\n');
            appendValue(block, GENDER, character.gender(), false);
            appendValue(block, TRAITS, character.traits(), false);
            appendValue(block, BACKGROUND, character.background(), true);
            appendValue(block, NOT_TYPO_OF, String.join(", ", character.notTypoOf()), false);
            character.other().forEach(line -> block.append(line).append('\n'));
        }
        return block.toString();
    }

    private static void appendValue(StringBuilder block, String key, String value, boolean onLinesBelow) {
        if (value.isEmpty()) {
            return;
        }
        // "*/" would end the block
        String safe = value.replace("*/", "* /");
        if (!onLinesBelow && !safe.contains("\n")) {
            block.append(key).append(": ").append(safe).append('\n');
            return;
        }
        block.append(key).append(":\n");
        safe.lines().forEach(line -> block.append(line.isBlank() ? "" : INDENT + line).append('\n'));
    }
}
