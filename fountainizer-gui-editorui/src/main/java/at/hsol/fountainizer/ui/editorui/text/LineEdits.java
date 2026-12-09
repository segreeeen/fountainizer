package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.text.ScriptEdits;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Edits by keys that work on lines: Enter starts a new element (spec, 4.38), Strg+Umschalt+Pfeil moves lines or a
 * take (4.39). Each gives one {@link ScriptEdits.Edit} (one step for undo), or null if there is nothing to do.
 */
public final class LineEdits {

    /** A title page entry: "Title:", "Draft date:" … at the start of the text (spec, 4.17). */
    private static final Pattern TITLE_PAGE_KEY = Pattern.compile("^\\s*[A-Za-z][A-Za-z ]*:.*");
    /** Starts of scene headings, which are in capitals too but are not characters. */
    private static final Pattern HEADING = Pattern.compile("(?i)^(\\.(?!\\.)|(INT|EXT|EST|INT\\.?/EXT|I/E)[ .]).*");

    private LineEdits() {
    }

    /**
     * Enter at the selection: two line breaks, a new element with an empty line above it; one where the next line
     * belongs right under this one (after a character or a parenthetical, on the title page, in an empty line), or
     * with {@code single} (Umschalt+Enter).
     */
    public static ScriptEdits.Edit enter(String text, int start, int end, Map<Integer, LineType> types,
                                         boolean single) {
        List<String> lines = lines(text);
        int line = lineOf(text, start);
        String breaks = single || oneBreakAfter(lines, line, types) ? "\n" : "\n\n";
        int caret = start + breaks.length();
        return new ScriptEdits.Edit(start, end, breaks, caret, caret);
    }

    private static boolean oneBreakAfter(List<String> lines, int line, Map<Integer, LineType> types) {
        String content = lines.get(line);
        if (content.isBlank() || inTitlePage(lines, line)) {
            return true;
        }
        LineType type = types.get(line);
        return type == LineType.CHARACTER || type == LineType.PARENTHETICAL
                || looksLikeCharacter(lines, line) || looksLikeParenthetical(lines, line);
    }

    /** On the title page: the first lines, up to the first empty one, if the first is an entry ("Title: …"). */
    private static boolean inTitlePage(List<String> lines, int line) {
        if (!TITLE_PAGE_KEY.matcher(lines.getFirst().replace("﻿", "")).matches()) {
            return false;
        }
        for (int i = 0; i <= line; i++) { // positions in the lines
            if (lines.get(i).isBlank()) {
                return false;
            }
        }
        return true;
    }

    /**
     * A character just typed, not parsed yet: after an empty line, "@Name" or a line in capitals that is no scene
     * heading and no transition.
     */
    private static boolean looksLikeCharacter(List<String> lines, int line) {
        if (line > 0 && !lines.get(line - 1).isBlank()) {
            return false;
        }
        String content = lines.get(line).strip();
        if (content.startsWith("@")) {
            return content.length() > 1;
        }
        String name = content.replaceAll("\\(.*\\)", "").replace("^", "").strip();
        return name.codePoints().anyMatch(Character::isLetter)
                && name.equals(name.toUpperCase(Locale.ROOT))
                && !HEADING.matcher(content).matches()
                && !content.endsWith("TO:") && !content.startsWith(">") && !content.startsWith("!");
    }

    /** "(leise)" right under a character or a line of dialogue. */
    private static boolean looksLikeParenthetical(List<String> lines, int line) {
        String content = lines.get(line).strip();
        return line > 0 && !lines.get(line - 1).isBlank() && content.startsWith("(") && content.endsWith(")");
    }

    /**
     * Moves what the cursor is in one up or down: in a character line its take (the character line and what follows
     * up to the next empty line), past the block before or after it; else the lines of the selection, past one line.
     * The selection goes along.
     */
    public static Optional<ScriptEdits.Edit> move(String text, int start, int end, boolean up,
                                                  Map<Integer, LineType> types) {
        List<String> lines = lines(text);
        List<Integer> starts = starts(lines);
        int first = lineOf(text, start);
        int last = lineOf(text, end);
        if (last > first && end == starts.get(last)) {
            last--; // a selection up to the start of a line does not take that line
        }
        boolean take = first == last && (types.get(first) == LineType.CHARACTER || looksLikeCharacter(lines, first));
        if (take) {
            while (last + 1 < lines.size() && !lines.get(last + 1).isBlank()) { // positions in the lines
                last++;
            }
        }
        int from;
        int to;
        List<String> moved = lines.subList(first, last + 1);
        List<String> replacement = new ArrayList<>();
        int newStart; // where the moved lines start in the replacement
        if (up) {
            int other = first - 1;
            if (take) {
                while (other >= 0 && lines.get(other).isBlank()) { // positions in the lines
                    other--;
                }
            }
            if (other < 0) {
                return Optional.empty();
            }
            int otherStart = other;
            while (take && otherStart > 0 && !lines.get(otherStart - 1).isBlank()) { // positions in the lines
                otherStart--;
            }
            from = otherStart;
            to = last;
            replacement.addAll(moved);
            newStart = 0;
            replacement.addAll(lines.subList(other + 1, first)); // the empty lines between stay between
            replacement.addAll(lines.subList(otherStart, other + 1));
        } else {
            int other = last + 1;
            if (take) {
                while (other < lines.size() && lines.get(other).isBlank()) { // positions in the lines
                    other++;
                }
            }
            if (other >= lines.size()) {
                return Optional.empty();
            }
            int otherEnd = other;
            // positions in the lines
            while (take && otherEnd + 1 < lines.size() && !lines.get(otherEnd + 1).isBlank()) {
                otherEnd++;
            }
            from = first;
            to = otherEnd;
            replacement.addAll(lines.subList(other, otherEnd + 1));
            replacement.addAll(lines.subList(last + 1, other));
            newStart = replacement.size();
            replacement.addAll(moved);
        }
        int fromOffset = starts.get(from);
        int toOffset = starts.get(to) + lines.get(to).length();
        String joined = String.join("\n", replacement);
        int shift = fromOffset + String.join("\n", replacement.subList(0, newStart)).length()
                + (newStart > 0 ? 1 : 0) - starts.get(first);
        return Optional.of(new ScriptEdits.Edit(fromOffset, toOffset, joined, start + shift, end + shift));
    }

    private static List<String> lines(String text) {
        return List.of(text.split("\n", -1));
    }

    private static List<Integer> starts(List<String> lines) {
        List<Integer> starts = new ArrayList<>(lines.size());
        int offset = 0;
        for (String line : lines) { // positions in the text
            starts.add(offset);
            offset += line.length() + 1;
        }
        return starts;
    }

    private static int lineOf(String text, int offset) {
        int line = 0;
        for (int i = 0; i < offset && i < text.length(); i++) { // positions in the lines
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        return line;
    }
}
