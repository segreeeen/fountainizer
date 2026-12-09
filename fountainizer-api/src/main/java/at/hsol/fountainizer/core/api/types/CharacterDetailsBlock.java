package at.hsol.fountainizer.core.api.types;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * The block at the end of a script with what is noted about its characters: a boneyard, so Fountain does not print
 * it and other programs keep it.
 *
 * <pre>
 * /* Fountainizer: Characters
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
 * every line indented by three spaces), characters an empty line apart. The block counts only at the very end of the
 * script; elsewhere it is an ordinary boneyard.
 */
public final class CharacterDetailsBlock {

    /** The first line of the block, after {@code /*}. */
    public static final String HEADER = "Fountainizer: Characters";

    private static final String GENDER = "Gender";
    private static final String TRAITS = "Traits";
    private static final String BACKGROUND = "Background";
    /** Names, comma separated (spec, 6.12); several words, so not matched by {@link #KEY}. */
    private static final String NOT_TYPO_OF = "Not a typo of";
    private static final Pattern NOT_TYPO_OF_LINE = Pattern.compile(
            Pattern.quote(NOT_TYPO_OF) + ":[ \t]*(.*)", Pattern.CASE_INSENSITIVE);
    private static final String INDENT = "   ";
    /** The block and nothing but white space after it, at the end of the text. */
    private static final Pattern AT_END = Pattern.compile(
            "(?:\\r?\\n)*/\\*[ \\t]*" + Pattern.quote(HEADER) + "[ \\t]*\\r?\\n((?:(?!\\*/)[\\s\\S])*)\\*/\\s*\\z");
    private static final Pattern KEY = Pattern.compile("([A-Za-z]+):[ \\t]*(.*)");

    private CharacterDetailsBlock() {
    }

    /**
     * A script split into its text and the details of its characters.
     *
     * @param script  the text without the block (and without the empty lines before it)
     * @param details by the name of the character, upper case, in the order of the block
     */
    public record Split(String script, Map<String, CharacterDetails> details) {
    }

    /** Takes the block from the end of {@code text}; without one, the text stays as it is and there are no details. */
    public static Split split(String text) {
        Matcher matcher = AT_END.matcher(text);
        if (!matcher.find()) {
            return new Split(text, Map.of());
        }
        return new Split(text.substring(0, matcher.start()), read(matcher.group(1)));
    }

    /** {@code script} with the block of {@code details} at its end; without details (or only empty ones) as it is. */
    public static String join(String script, Collection<CharacterDetails> details) {
        String block = write(details);
        if (block.isEmpty()) {
            return script;
        }
        String end = script.isEmpty() || script.endsWith("\n") ? "\n" : "\n\n";
        return script + end + block;
    }

    /** The key under which {@code name} is kept: upper case, trimmed. */
    public static String key(String name) {
        return name.strip().toUpperCase(Locale.ROOT);
    }

    /** The entries of a block's content (what is between the header line and its end). */
    static Map<String, CharacterDetails> read(String content) {
        Map<String, CharacterDetails> details = new LinkedHashMap<>();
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
            details.put(key(name), new CharacterDetails(name, gender, traits, background, notTypoOf, other));
        }
        return details;
    }

    private static boolean isIndented(String line) {
        return line.startsWith(INDENT) || line.startsWith("\t");
    }

    /** The block of {@code details}, ending with a line break; empty if all are empty. */
    public static String write(Collection<CharacterDetails> details) {
        StringBuilder block = new StringBuilder();
        for (CharacterDetails character : details) {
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
        if (block.isEmpty()) {
            return "";
        }
        return "/* " + HEADER + "\n" + block + "*/\n";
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
