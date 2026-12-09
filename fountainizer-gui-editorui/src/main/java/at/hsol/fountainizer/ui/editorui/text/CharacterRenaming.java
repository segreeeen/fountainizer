package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.types.CharacterDetailsBlock;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where a character's name stands in a script, to rename it (spec, 4.35) or to merge characters into one (4.36):
 * only in character lines, never in the running text. Found are the name over a dialogue ("ROBERT", "@McCLANE",
 * "ROBERT (V.O.)", "BOB^"), every name of a group ("ROBERT + ALICE"), the full name of a line with short names
 * ("ROBERT = ROB", not the short names) and the character to highlight in the options of the script
 * ("Fountainizer: highlight ROBERT").
 */
public final class CharacterRenaming {

    private static final Pattern OPTIONS_LINE = Pattern.compile("(?i)^\\s*" + ScriptOptions.KEY + ":(.*)$");
    private static final Pattern HIGHLIGHT = Pattern.compile("(?i)(?:^|,)\\s*highlight\\s+([^,]*?)\\s*(?=,|$)");

    private CharacterRenaming() {
    }

    /** A change of the text: from {@code start} to {@code end} (exclusive) becomes {@code replacement}. */
    public record Edit(int start, int end, String replacement) {
    }

    /**
     * The changes that give the characters {@code names} the name {@code to}, in their order. In character lines a
     * name with a small letter (or without any letter) gets an {@code @}, as Fountain needs it to see a character
     * there; a name in capitals loses it, it does not need one.
     */
    public static List<Edit> edits(String text, Map<Integer, LineType> lineTypes, Set<String> names, String to) {
        boolean needsAt = needsAt(to);
        return places(text, lineTypes, names).stream().map(place -> edit(place, to, needsAt)).toList();
    }

    /** The edit that gives the name at {@code place} the name {@code to}, with an {@code @} if it needs one. */
    private static Edit edit(Place place, String to, boolean needsAt) {
        if (!place.characterLine()) {
            return new Edit(place.start(), place.end(), to);
        }
        if (needsAt) {
            return new Edit(place.start(), place.end(), place.at() >= 0 ? to : "@" + to);
        }
        return new Edit(place.at() >= 0 ? place.at() : place.start(), place.end(), to);
    }

    /** Whether a character of that name needs an {@code @} to be seen as one: with a small letter or no letter. */
    static boolean needsAt(String name) {
        return !name.equals(name.toUpperCase(Locale.ROOT))
                || name.codePoints().noneMatch(Character::isLetter);
    }

    /**
     * Where a name stands: in a character line ({@code at} the position of an {@code @} before it, -1 for none), or
     * in the options of the title page.
     */
    record Place(int start, int end, boolean characterLine, int at) {
    }

    /**
     * The places in {@code text} where one of {@code names} (as {@link CharacterDetailsBlock#key}) stands as a
     * character, in their order; {@code lineTypes} by line, from 0.
     */
    static List<Place> places(String text, Map<Integer, LineType> lineTypes, Set<String> names) {
        List<Place> places = new ArrayList<>();
        int lineStart = 0;
        int line = 0;
        boolean titlePage = true; // the title page is the first block, up to the first empty line
        while (lineStart <= text.length()) { // positions in the text
            int lineEnd = text.indexOf('\n', lineStart);
            if (lineEnd < 0) {
                lineEnd = text.length();
            }
            String content = text.substring(lineStart, lineEnd);
            if (content.isBlank()) {
                titlePage = false;
            } else if (titlePage) {
                highlighted(content, lineStart, names, places);
            }
            if (lineTypes.get(line) == LineType.CHARACTER) {
                characterLine(content, lineStart, names, places);
            }
            lineStart = lineEnd + 1;
            line++;
        }
        return places;
    }

    /**
     * The names in a character line: of every speaker of a group, before an extension; of a short name line the
     * first.
     */
    private static void characterLine(String content, int offset, Set<String> names, List<Place> places) {
        int end = content.indexOf('=');
        if (end < 0) {
            end = content.length();
        }
        int start = 0;
        while (start < end) { // positions in the text
            int plus = content.indexOf('+', start);
            int partEnd = plus < 0 || plus > end ? end : plus;
            speaker(content, start, partEnd, offset, names, places);
            start = partEnd + 1;
        }
    }

    /** One speaker: {@code [@]NAME [(EXTENSION)] [^]} between {@code from} and {@code to}. */
    private static void speaker(String content, int from, int to, int offset, Set<String> names,
                                List<Place> places) {
        int start = from;
        int at = -1;
        // positions in the text
        while (start < to && (Character.isWhitespace(content.charAt(start)) || content.charAt(start) == '@')) {
            if (content.charAt(start) == '@') {
                at = offset + start;
            }
            start++;
        }
        int end = start;
        while (end < to && content.charAt(end) != '(' && content.charAt(end) != '^') { // positions in the text
            end++;
        }
        while (end > start && Character.isWhitespace(content.charAt(end - 1))) { // positions in the text
            end--;
        }
        if (end > start && names.contains(CharacterDetailsBlock.key(content.substring(start, end)))) {
            places.add(new Place(offset + start, offset + end, true, at));
        }
    }

    /** The character in "highlight NAME" of the options line of the title page. */
    private static void highlighted(String content, int offset, Set<String> names, List<Place> places) {
        Matcher line = OPTIONS_LINE.matcher(content);
        if (!line.matches()) {
            return;
        }
        HIGHLIGHT.matcher(line.group(1)).results()
                .filter(highlight -> names.contains(CharacterDetailsBlock.key(highlight.group(1))))
                .map(highlight -> {
                    int start = offset + line.start(1) + highlight.start(1);
                    return new Place(start, start + highlight.group(1).length(), false, -1);
                })
                .forEach(places::add);
    }

    /**
     * A new name as a character takes it: as typed, without spaces around and with single spaces inside, without an
     * {@code @} in front (it is added where needed); empty if there is none.
     */
    public static String cleaned(String name) {
        String cleaned = name.strip().replaceAll("\\s+", " ");
        return cleaned.startsWith("@") ? cleaned.substring(1).strip() : cleaned;
    }
}
