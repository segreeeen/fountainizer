package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.types.FountainizerBlock;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Where a character's name stands in a script, to rename it or to merge characters into one:
 * only in character lines, never in the running text. Found are the name over a dialogue ("ROBERT", "@McCLANE",
 * "ROBERT (V.O.)", "BOB^"), every name of a group ("ROBERT + ALICE"), the full name of a line with short names
 * ("ROBERT = ROB", not the short names). The character to highlight in the options of the script is not in the
 * text; the document renames it there.
 */
public final class CharacterRenaming {

    private CharacterRenaming() {
    }

    /** A change of the text: from {@code start} to {@code end} (exclusive) becomes {@code replacement}. */
    public record Edit(int start, int end, String replacement) {
    }

    /**
     * The changes that give the characters {@code names} the name {@code to}, in their order.
     * <p>
     * Fountain sees a character line without {@code @} only if everything before an extension is in capitals, and an
     * {@code @} counts only at the start of the line. So whether a line needs one is decided for the whole line as it
     * is after renaming, with every other name in it ("ALICE + McCLANE", "ROBERT = Rob"): a line that needs one gets
     * it at its start, a line that no longer needs one loses it. An {@code @} in front of a renamed name further in
     * the line goes away, as Fountain would read it as part of the name.
     */
    public static List<Edit> edits(String text, Map<Integer, LineType> lineTypes, Set<String> names, String to) {
        List<Edit> edits = new ArrayList<>();
        forEachCharacterLine(text, lineTypes, (content, offset) -> {
            List<Place> places = new ArrayList<>();
            characterLine(content, offset, names, places);
            if (!places.isEmpty()) {
                edits.addAll(lineEdits(content, offset, places, to));
            }
        });
        return edits;
    }

    /** {@code text} with {@code edits} made (in the order of the text, not overlapping). */
    public static String applied(String text, List<Edit> edits) {
        StringBuilder changed = new StringBuilder(text);
        for (int i = edits.size() - 1; i >= 0; i--) { // from the end: the places before keep their positions
            changed.replace(edits.get(i).start(), edits.get(i).end(), edits.get(i).replacement());
        }
        return changed.toString();
    }

    /** The changes of one character line that gives the names at {@code places} the name {@code to}. */
    private static List<Edit> lineEdits(String content, int offset, List<Place> places, String to) {
        int nameStart = firstNonWhitespace(content);
        int leadingAt = nameStart < content.length() && content.charAt(nameStart) == '@' ? offset + nameStart : -1;

        // each name with the @ in front of it, unless that is the @ of the line
        List<Edit> names = places.stream()
                .map(place -> new Edit(place.at() >= 0 && place.at() != leadingAt ? place.at() : place.start(),
                        place.end(), to))
                .toList();
        StringBuilder renamed = new StringBuilder(content);
        for (int i = names.size() - 1; i >= 0; i--) { // from the end: the places before keep their positions
            renamed.replace(names.get(i).start() - offset, names.get(i).end() - offset, to);
        }
        if (leadingAt >= 0) {
            renamed.deleteCharAt(leadingAt - offset);
        }
        boolean needsAt = lineNeedsAt(renamed.toString());

        List<Edit> edits = new ArrayList<>(names);
        Edit first = names.get(0);
        if (needsAt && leadingAt < 0) {
            int at = offset + nameStart;
            if (first.start() == at) { // one change where both meet, so that they keep their order
                edits.set(0, new Edit(first.start(), first.end(), "@" + to));
            } else {
                edits.add(0, new Edit(at, at, "@"));
            }
        } else if (!needsAt && leadingAt >= 0) {
            if (content.substring(leadingAt + 1 - offset, first.start() - offset).isBlank()) {
                edits.set(0, new Edit(leadingAt, first.end(), to)); // "@ McCLANE" becomes "JOHN"
            } else {
                edits.add(0, new Edit(leadingAt, leadingAt + 1, ""));
            }
        }
        return edits;
    }

    /**
     * Whether a character line (without an {@code @} at its start) needs one to be seen as a character line: when
     * what stands before an extension has a small letter or no letter at all. An extension may be in small letters
     * ("ANNA (cont'd)").
     */
    static boolean lineNeedsAt(String line) {
        int extension = line.indexOf('(');
        String names = (extension < 0 ? line : line.substring(0, extension)).strip();
        return names.isEmpty() || needsAt(names);
    }

    private static int firstNonWhitespace(String content) {
        int index = 0;
        while (index < content.length() && Character.isWhitespace(content.charAt(index))) { // positions in the line
            index++;
        }
        return index;
    }

    /** Whether a character of that name needs an {@code @} to be seen as one: with a small letter or no letter. */
    static boolean needsAt(String name) {
        return !name.equals(name.toUpperCase(Locale.ROOT))
                || name.codePoints().noneMatch(Character::isLetter);
    }

    /** Where a name stands in a character line; {@code at} the position of an {@code @} before it, -1 for none. */
    record Place(int start, int end, int at) {
    }

    /**
     * The places in {@code text} where one of {@code names} (as {@link FountainizerBlock#key}) stands as a
     * character, in their order; {@code lineTypes} by line, from 0.
     */
    static List<Place> places(String text, Map<Integer, LineType> lineTypes, Set<String> names) {
        List<Place> places = new ArrayList<>();
        forEachCharacterLine(text, lineTypes, (content, offset) -> characterLine(content, offset, names, places));
        return places;
    }

    /** What is done with a character line: its text and the position of its start in the whole text. */
    private interface LineAction {
        void accept(String content, int offset);
    }

    /** Hands every character line of {@code text} to {@code action}, in their order. */
    private static void forEachCharacterLine(String text, Map<Integer, LineType> lineTypes, LineAction action) {
        int lineStart = 0;
        int line = 0;
        while (lineStart <= text.length()) { // positions in the text
            int lineEnd = text.indexOf('\n', lineStart);
            if (lineEnd < 0) {
                lineEnd = text.length();
            }
            if (lineTypes.get(line) == LineType.CHARACTER) {
                action.accept(text.substring(lineStart, lineEnd), lineStart);
            }
            lineStart = lineEnd + 1;
            line++;
        }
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
        if (end > start && names.contains(FountainizerBlock.key(content.substring(start, end)))) {
            places.add(new Place(offset + start, offset + end, at));
        }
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
