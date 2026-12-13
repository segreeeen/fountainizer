package at.felixb.fountainizer.ui.editorui.text;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The part of a character name that is being typed at the cursor, if the cursor is in a line that can become a
 * character line. {@code start} is the column where the name begins, {@code prefix} what is typed of it so far
 * (may be empty, e.g. at the start of an empty line). {@code otherSpeakers} are the names written before it in a
 * group line ({@code ALICE} in {@code ALICE + B}), as written.
 * <p>
 * A character line follows an empty line and is written in uppercase, or starts with {@code @} (then any case is
 * allowed: {@code @McCLANE}). In a group line every speaker after {@code +} is a name of its own
 * ({@code ALICE + B}).
 */
public record TypedName(int start, String prefix, List<String> otherSpeakers) {

    private static final char FORCED_CHARACTER = '@';
    private static final char GROUP_SEPARATOR = '+';
    /** What a name can consist of; an extension "(" or a definition "=" ends the name. */
    private static final Pattern NAME_CHARACTERS = Pattern.compile("[\\p{L}\\p{N} .'&-]*");

    /**
     * @param lineBeforeCaret the text of the cursor line up to the cursor
     * @param lineAfterCaret  the rest of the cursor line; names are only completed at the end of a line
     * @param afterEmptyLine  whether the line before is empty (or there is none)
     */
    public static Optional<TypedName> at(String lineBeforeCaret, String lineAfterCaret, boolean afterEmptyLine) {
        if (!afterEmptyLine || !lineAfterCaret.isBlank()) {
            return Optional.empty();
        }
        boolean forced = lineBeforeCaret.indexOf(FORCED_CHARACTER) == 0;
        if (!forced && !lineBeforeCaret.equals(lineBeforeCaret.toUpperCase())) {
            return Optional.empty(); // lowercase: action
        }

        int start = Math.max(lineBeforeCaret.lastIndexOf(GROUP_SEPARATOR) + 1, forced ? 1 : 0);
        while (start < lineBeforeCaret.length() && lineBeforeCaret.charAt(start) == ' ') { // positions in the line
            start++;
        }
        String prefix = lineBeforeCaret.substring(start);
        if (!NAME_CHARACTERS.matcher(prefix).matches()) {
            return Optional.empty();
        }
        List<String> otherSpeakers = Arrays.stream(lineBeforeCaret.substring(forced ? 1 : 0, start).split("\\+"))
                .map(String::trim)
                .filter(speaker -> !speaker.isEmpty())
                .toList();
        return Optional.of(new TypedName(start, prefix, otherSpeakers));
    }

    /**
     * The cursor line up to the cursor once {@code name} replaces what is typed of it. A name that is only read as
     * a character with {@code @} before it ({@link #needsForcing}) gets one at the start of the line, unless the
     * line has one already.
     *
     * @param lineBeforeCaret the text of the cursor line up to the cursor, as given to {@link #at}
     */
    public String complete(String lineBeforeCaret, String name) {
        String completed = lineBeforeCaret.substring(0, start) + name;
        boolean forced = lineBeforeCaret.indexOf(FORCED_CHARACTER) == 0;
        return !forced && needsForcing(name) ? FORCED_CHARACTER + completed : completed;
    }

    /**
     * Whether a character line with this name must start with {@code @}: without it, only a line in uppercase with at
     * least one letter is a character line ({@code McCLANE} needs it, {@code ANNA} does not).
     */
    public static boolean needsForcing(String name) {
        return !name.equals(name.toUpperCase()) || name.chars().noneMatch(Character::isLetter);
    }
}
