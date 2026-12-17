package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.text.ScriptEdits;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.regex.Pattern;

/**
 * Edits that work on lines: Enter starts a new element, Strg+Umschalt+Pfeil moves lines or a block, and a block
 * dragged with Strg+Umschalt goes elsewhere. Each gives one {@link ScriptEdits.Edit} (one step for undo), or nothing
 * if there is nothing to do. A block is a run of lines without an empty line, such as an action of several lines or
 * a character with its dialogue.
 */
public final class LineEdits {

    /** A title page entry: "Title:", "Draft date:" … at the start of the text. */
    /** Starts of scene headings, which are in capitals too but are not characters. */
    private static final Pattern HEADING = Pattern.compile("(?i)^(\\.(?!\\.)|(INT|EXT|EST|INT\\.?/EXT|I/E)[ .]).*");

    private LineEdits() {
    }

    /**
     * Enter at the selection: two line breaks, a new element with an empty line above it; one where the next line
     * belongs right under this one (after a character or a parenthetical, on the title page, in an empty line), or
     * with {@code single} (Umschalt+Enter). Enter in a parenthetical, between its brackets, does not cut it: the
     * new line comes after it.
     */
    public static ScriptEdits.Edit enter(String text, int start, int end, Map<Integer, LineType> types,
                                         boolean single) {
        List<String> lines = lines(text);
        int line = lineOf(text, start);
        int lineStart = starts(lines).get(line);
        if (!single && start == end && isParenthetical(lines, line, types)
                && start - lineStart > lines.get(line).indexOf('(')) {
            start = lineStart + lines.get(line).length(); // behind the closing bracket
            end = start;
        }
        String breaks = single || oneBreakAfter(lines, line, types) ? "\n" : "\n\n";
        int caret = start + breaks.length();
        return new ScriptEdits.Edit(start, end, breaks, caret, caret);
    }

    private static boolean oneBreakAfter(List<String> lines, int line, Map<Integer, LineType> types) {
        String content = lines.get(line);
        if (content.isBlank() || TitlePage.contains(lines, line)) {
            return true;
        }
        if (looksLikeHeading(lines, line)) {
            // by its text, as a parse that is not done yet may know the line only as its first letters: as action
            return false;
        }
        LineType type = types.get(line);
        // action goes on in the next line as often as a new element begins: one break, the next Enter makes it two
        return type == LineType.CHARACTER || type == LineType.PARENTHETICAL || type == LineType.ACTION
                || looksLikeCharacter(lines, line) || looksLikeParenthetical(lines, line);
    }

    /**
     * Whether {@code line} is a character that is being written: after an empty line (or {@code above} null at the
     * start of the text), "@Name" or a line in capitals that is no scene heading and no transition. The parser
     * makes it a character only once a line of dialogue follows it.
     */
    public static boolean looksLikeCharacter(String above, String line) {
        return looksLikeCharacter(above == null ? List.of(line) : List.of(above, line), above == null ? 0 : 1);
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

    /** A scene heading: "INT. …", "EXT. …" or ".KÜCHE" after an empty line or at the start of the text. */
    private static boolean looksLikeHeading(List<String> lines, int line) {
        return (line == 0 || lines.get(line - 1).isBlank()) && HEADING.matcher(lines.get(line).strip()).matches();
    }

    /** A parenthetical as parsed, or as it looks: "(leise)" right under a character or a line of dialogue. */
    private static boolean isParenthetical(List<String> lines, int line, Map<Integer, LineType> types) {
        String content = lines.get(line).strip();
        return content.startsWith("(") && content.endsWith(")")
                && (types.get(line) == LineType.PARENTHETICAL || looksLikeParenthetical(lines, line));
    }

    /** "(leise)" right under a character or a line of dialogue. */
    private static boolean looksLikeParenthetical(List<String> lines, int line) {
        String content = lines.get(line).strip();
        return line > 0 && !lines.get(line - 1).isBlank() && content.startsWith("(") && content.endsWith(")");
    }

    /**
     * Tab in a dialogue, at the cursor: in a line with text it goes on in a new line of dialogue below, which takes
     * the text after the cursor; in a parenthetical with text the new line comes after the parenthetical. An empty
     * line becomes a parenthetical, "()" with the cursor between, and an empty parenthetical becomes an empty line
     * again. Before the text of a line nothing changes. None outside a dialogue, in a line that is not below a character in the same paragraph, and with a
     * selection. The paragraph's first line counts as a character if the parse says so or it looks like one, so a
     * parse that is not done yet does not decide.
     */
    public static Optional<ScriptEdits.Edit> tabInDialogue(String text, int start, int end,
                                                           Map<Integer, LineType> types) {
        if (start != end) {
            return Optional.empty();
        }
        List<String> lines = lines(text);
        int line = lineOf(text, start);
        int first = blockStart(lines, line);
        if (first == line || types.get(first) != LineType.CHARACTER && !looksLikeCharacter(lines, first)) {
            return Optional.empty();
        }
        String content = lines.get(line);
        int lineStart = starts(lines).get(line);
        int lineEnd = lineStart + content.length();
        String indent = content.substring(0, content.length() - content.stripLeading().length());
        String body = content.strip();
        if (body.isEmpty()) {
            int cursor = lineStart + indent.length() + 1;
            return Optional.of(new ScriptEdits.Edit(lineStart, lineEnd, indent + "()", cursor, cursor));
        }
        if (body.equals("()")) {
            int cursor = lineStart + indent.length();
            return Optional.of(new ScriptEdits.Edit(lineStart, lineEnd, indent, cursor, cursor));
        }
        if (body.startsWith("(") && body.endsWith(")")) {
            return Optional.of(new ScriptEdits.Edit(lineEnd, lineEnd, "\n", lineEnd + 1, lineEnd + 1));
        }
        // the spaces where the line is split go: none ends the line above, none starts the new one
        String before = text.substring(lineStart, start).stripTrailing();
        if (before.isBlank()) {
            // a split before the text would leave an empty line, which ends the dialogue: nothing changes
            return Optional.of(new ScriptEdits.Edit(start, start, "", start, start));
        }
        String after = text.substring(start, lineEnd).stripLeading();
        int cursor = lineStart + before.length() + 1;
        return Optional.of(new ScriptEdits.Edit(lineStart, lineEnd, before + "\n" + after, cursor, cursor));
    }

    /** The lines {@code first} to {@code last} of a block, from 0. */
    public record Block(int first, int last) {
    }

    /**
     * Moves what the cursor is in one up or down: without a selection the block it is in, past the block before or
     * after it, so that the empty lines between them stay between; with a selection, in an empty line and on the
     * title page the lines of the selection or the cursor, past one line. A block does not go ahead of the title
     * page. The selection goes along.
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
        boolean block = start == end && !lines.get(first).isBlank() && !isTitlePage(types, first);
        if (block) {
            first = blockStart(lines, first);
            last = blockEnd(lines, last);
        }
        int from;
        int to;
        List<String> moved = lines.subList(first, last + 1);
        List<String> replacement = new ArrayList<>();
        int newStart; // where the moved lines start in the replacement
        if (up) {
            int other = first - 1;
            if (block) {
                while (other >= 0 && lines.get(other).isBlank()) { // positions in the lines
                    other--;
                }
            }
            if (other < 0) {
                return Optional.empty();
            }
            int otherStart = block ? blockStart(lines, other) : other;
            if (block && isTitlePage(types, otherStart)) {
                return Optional.empty();
            }
            from = otherStart;
            to = last;
            replacement.addAll(moved);
            newStart = 0;
            replacement.addAll(lines.subList(other + 1, first)); // the empty lines between stay between
            replacement.addAll(lines.subList(otherStart, other + 1));
        } else {
            int other = block ? nextBlock(lines, last) : last + 1;
            if (other >= lines.size()) {
                return Optional.empty();
            }
            int otherEnd = block ? blockEnd(lines, other) : other;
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

    /** The block {@code line} is in; nothing for an empty line and on the title page, which stays where it is. */
    public static Optional<Block> blockAt(String text, int line, Map<Integer, LineType> types) {
        List<String> lines = lines(text);
        if (line < 0 || line >= lines.size() || lines.get(line).isBlank() || isTitlePage(types, line)) {
            return Optional.empty();
        }
        return Optional.of(new Block(blockStart(lines, line), blockEnd(lines, line)));
    }

    /**
     * Where {@code dragged} goes when it is dropped over the line {@code over}: before the block there if over its
     * upper half, else after it; over an empty line before the next block, never ahead of the title page. Gives the
     * line the block then starts at now, the number of lines for after the last block, and nothing where the drop
     * would change nothing.
     */
    public static OptionalInt dropLine(String text, Block dragged, int over, boolean upperHalf,
                                       Map<Integer, LineType> types) {
        List<String> lines = lines(text);
        int line = Math.clamp(over, 0, lines.size() - 1);
        int target;
        if (lines.get(line).isBlank()) {
            target = nextBlock(lines, line);
        } else {
            int first = blockStart(lines, line);
            int last = blockEnd(lines, line);
            double position = line - first + (upperHalf ? 0.25 : 0.75);
            boolean before = !isTitlePage(types, first) && position < (last - first + 1) / 2.0;
            target = before ? first : nextBlock(lines, last);
        }
        if (target == dragged.first() || target == nextBlock(lines, dragged.last())) {
            return OptionalInt.empty(); // where it is already
        }
        return OptionalInt.of(target);
    }

    /**
     * Moves {@code block} so that it starts at {@code target} (a line {@link #dropLine} gives), with an empty line
     * between it and its new neighbors; the empty lines it leaves go with it. The cursor goes to its start.
     */
    public static ScriptEdits.Edit moveTo(String text, Block block, int target) {
        List<String> lines = new ArrayList<>(lines(text));
        boolean atEnd = target >= lines.size(); // after the last block
        List<String> moved = new ArrayList<>(lines.subList(block.first(), block.last() + 1));
        int next = nextBlock(lines, block.last());
        int removeFrom = block.first();
        int removeTo = next; // exclusive: the block and the empty lines after it
        if (next >= lines.size()) { // the last block: the empty lines before it, those at the end stay
            while (removeFrom > 0 && lines.get(removeFrom - 1).isBlank()) { // positions in the lines
                removeFrom--;
            }
            removeTo = block.last() + 1;
        }
        lines.subList(removeFrom, removeTo).clear();
        int at = target > block.last() ? target - (removeTo - removeFrom) : target;
        int movedStart;
        if (!atEnd) {
            movedStart = at;
            moved.add("");
            lines.addAll(at, moved);
        } else {
            int end = lines.size();
            while (end > 0 && lines.get(end - 1).isBlank()) { // positions in the lines
                end--;
            }
            moved.addFirst("");
            lines.addAll(end, moved);
            movedStart = end + 1;
        }
        String changed = String.join("\n", lines);
        int caret = starts(lines).get(movedStart);
        int prefix = 0;
        int limit = Math.min(text.length(), changed.length());
        while (prefix < limit && text.charAt(prefix) == changed.charAt(prefix)) { // positions in the text
            prefix++;
        }
        int suffix = 0;
        while (suffix < limit - prefix
                && text.charAt(text.length() - 1 - suffix) == changed.charAt(changed.length() - 1 - suffix)) {
            suffix++;
        }
        return new ScriptEdits.Edit(prefix, text.length() - suffix,
                changed.substring(prefix, changed.length() - suffix), caret, caret);
    }

    private static boolean isTitlePage(Map<Integer, LineType> types, int line) {
        LineType type = types.get(line);
        return type != null && type.name().startsWith("TITLEPAGE");
    }

    private static int blockStart(List<String> lines, int line) {
        int first = line;
        while (first > 0 && !lines.get(first - 1).isBlank()) { // positions in the lines
            first--;
        }
        return first;
    }

    private static int blockEnd(List<String> lines, int line) {
        int last = line;
        while (last + 1 < lines.size() && !lines.get(last + 1).isBlank()) { // positions in the lines
            last++;
        }
        return last;
    }

    /** The first line of the block after the line {@code line}, or the number of lines if none follows. */
    private static int nextBlock(List<String> lines, int line) {
        int next = line + 1;
        while (next < lines.size() && lines.get(next).isBlank()) { // positions in the lines
            next++;
        }
        return next;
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
