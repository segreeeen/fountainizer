package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import at.hsol.fountainizer.ui.editorui.text.EmphasisToggle.Action;
import at.hsol.fountainizer.ui.editorui.text.EmphasisToggle;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * The changes of the toolbar (spec, 4.12), on the text of the editor. Each one is a single replacement, so it is
 * one step for undo; all of them work as a switch: what is there already is taken away.
 */
public final class ScriptEdits {

    /** Replace {@code from}–{@code to} by {@code replacement}, then select {@code selectionStart}–{@code End}. */
    public record Edit(int from, int to, String replacement, int selectionStart, int selectionEnd) {
    }

    /** What marks a line as a certain element (https://fountain.io/syntax). */
    public enum LineMark {
        HEADING("."), CHARACTER("@"), TRANSITION(">"), CENTERED(">"), LYRICS("~");

        private final String prefix;

        LineMark(String prefix) {
            this.prefix = prefix;
        }
    }

    private static final Pattern PAGE_BREAK = Pattern.compile("\\s*={3,}\\s*");
    private static final String CENTERED_END = "<";

    private ScriptEdits() {
    }

    // ---- Emphasis ----

    /**
     * Bold, italic or underline for the selection, line by line (Fountain emphasizes only within a line): removed
     * if all of the selection has it, else added. Without a selection see {@link EmphasisToggle#atCursor}. None if
     * only blanks are selected: there is nothing to emphasize.
     */
    public static Optional<Edit> toggleEmphasis(String text, int start, int end, Kind kind) {
        Lines lines = Lines.of(text, start, end);
        if (start == end) {
            String line = lines.text(0);
            int column = start - lines.start(0);
            EmphasisToggle.Result result = EmphasisToggle.atCursor(line, column, kind);
            return Optional.of(lines.replaceWith(List.of(result.line()), lines.start(0) + result.selectionStart(),
                    lines.start(0) + result.selectionEnd()));
        }
        boolean all = true;
        boolean any = false;
        for (int i = 0; i < lines.count(); i++) { // positions in the lines
            if (EmphasisToggle.hasText(lines.text(i), lines.from(i, start), lines.to(i, end))) {
                any = true;
                all &= EmphasisToggle.has(lines.text(i), lines.from(i, start), lines.to(i, end), kind);
            }
        }
        Action action = any && all ? Action.REMOVE : Action.ADD;
        List<String> changed = new ArrayList<>();
        int selectionStart = -1;
        int selectionEnd = -1;
        int offset = lines.start(0);
        for (int i = 0; i < lines.count(); i++) { // positions in the lines
            String line = lines.text(i);
            int from = lines.from(i, start);
            int to = lines.to(i, end);
            if (EmphasisToggle.hasText(line, from, to)) {
                EmphasisToggle.Result result = EmphasisToggle.apply(line, from, to, kind, action);
                if (selectionStart < 0) {
                    selectionStart = offset + result.selectionStart();
                }
                selectionEnd = offset + result.selectionEnd();
                line = result.line();
            }
            changed.add(line);
            offset += line.length() + 1;
        }
        if (selectionStart < 0) {
            return Optional.empty();
        }
        return Optional.of(lines.replaceWith(changed, selectionStart, selectionEnd));
    }

    // ---- Around the selection ----

    /**
     * A note ({@code [[ ]]}) or boneyard ({@code /* *}{@code /}) around the selection; taken away if the selection
     * is one already, with or without its marks selected. Without a selection: inside one the marks go, else an
     * empty pair is put in and the cursor goes between.
     */
    public static Edit toggleAround(String text, int start, int end, String open, String close) {
        String selected = text.substring(start, end);
        if (selected.length() >= open.length() + close.length() && selected.startsWith(open)
                && selected.endsWith(close)) {
            String inner = selected.substring(open.length(), selected.length() - close.length());
            return new Edit(start, end, inner, start, start + inner.length());
        }
        if (start == end) {
            // inside a pair: one opened before the cursor that closes only after it
            int opened = start >= open.length() ? text.lastIndexOf(open, start - open.length()) : -1;
            int closed = opened < 0 ? -1 : text.indexOf(close, opened + open.length());
            if (opened >= 0 && closed >= start) {
                String inner = text.substring(opened + open.length(), closed);
                return new Edit(opened, closed + close.length(), inner, start - open.length(),
                        start - open.length());
            }
            return new Edit(start, end, open + close, start + open.length(), start + open.length());
        }
        boolean marksOutside = start >= open.length() && text.startsWith(open, start - open.length())
                && text.startsWith(close, end);
        if (marksOutside) {
            return new Edit(start - open.length(), end + close.length(), selected, start - open.length(),
                    end - open.length());
        }
        return new Edit(start, end, open + selected + close, start + open.length(), end + open.length());
    }

    // ---- Lines ----

    /**
     * Forces the lines of the selection (or of the cursor) to be an element: taken away if all of them are one
     * already. A line has one forced element at most, so another one is replaced. Empty lines stay as they are.
     */
    public static Edit toggleLineMark(String text, int start, int end, LineMark mark) {
        Lines lines = Lines.of(text, start, end);
        List<String> filled = lines.lines().stream().filter(line -> !line.isBlank()).toList();
        boolean remove = !filled.isEmpty() && filled.stream().allMatch(line -> markOf(line).equals(Optional.of(mark)));
        List<String> changed = lines.lines().stream()
                .map(line -> line.isBlank() ? line : remove ? withoutMark(line) : withMark(withoutMark(line), mark))
                .toList();
        // the cursor or selection keeps its place in the text of the line
        int first = lines.start(0);
        int newStart = first + shifted(lines.text(0), changed.getFirst(), start - first);
        int lastStart = first;
        for (int i = 0; i < lines.count() - 1; i++) { // positions in the lines
            lastStart += changed.get(i).length() + 1;
        }
        int last = lines.count() - 1;
        int newEnd = lastStart + shifted(lines.text(last), changed.get(last), end - lines.start(last));
        return lines.replaceWith(changed, newStart, Math.max(newStart, newEnd));
    }

    /** The forced element of a line; none if it has none. */
    static Optional<LineMark> markOf(String line) {
        String stripped = line.strip();
        if (stripped.startsWith(">") && stripped.endsWith(CENTERED_END) && stripped.length() > 1) {
            return Optional.of(LineMark.CENTERED);
        }
        if (stripped.startsWith(">")) {
            return Optional.of(LineMark.TRANSITION);
        }
        if (stripped.startsWith(".") && !stripped.startsWith("..")) {
            return Optional.of(LineMark.HEADING);
        }
        if (stripped.startsWith("@")) {
            return Optional.of(LineMark.CHARACTER);
        }
        if (stripped.startsWith("~")) {
            return Optional.of(LineMark.LYRICS);
        }
        return Optional.empty();
    }

    private static String withoutMark(String line) {
        return markOf(line).map(mark -> withoutMark(line, mark)).orElse(line);
    }

    private static String withoutMark(String line, LineMark mark) {
        String text = line.strip().substring(1);
        if (mark == LineMark.CENTERED) {
            text = text.substring(0, text.length() - CENTERED_END.length());
            return text.strip();
        }
        return mark == LineMark.TRANSITION ? text.stripLeading() : text;
    }

    private static String withMark(String plain, LineMark mark) {
        return switch (mark) {
            case CENTERED -> "> " + plain.strip() + " " + CENTERED_END;
            case TRANSITION -> "> " + plain.stripLeading();
            default -> mark.prefix + plain.stripLeading();
        };
    }

    /** Where a column of {@code old} is in {@code changed}: the text inside the marks keeps its place. */
    private static int shifted(String old, String changed, int column) {
        if (old.isBlank() || changed.isBlank()) {
            return Math.min(column, changed.length());
        }
        String oldText = withoutMark(old).strip();
        String newText = withoutMark(changed).strip();
        int oldStart = old.indexOf(oldText);
        int newStart = changed.indexOf(newText);
        return Math.clamp(column - oldStart + newStart, newStart, newStart + newText.length());
    }

    /**
     * A page break ({@code ===}) as a line of its own after the line of the cursor; if the cursor is on a page
     * break, it is taken away. An empty line becomes the page break.
     */
    public static Edit togglePageBreak(String text, int cursor) {
        Lines lines = Lines.of(text, cursor, cursor);
        String line = lines.text(0);
        int lineStart = lines.start(0);
        if (PAGE_BREAK.matcher(line).matches()) {
            int to = lineStart + line.length();
            int from = lineStart;
            if (to < text.length()) {
                to++; // with its line break
            } else if (from > 0) {
                from--;
            }
            return new Edit(from, to, "", from, from);
        }
        if (line.isBlank()) {
            return new Edit(lineStart, lineStart + line.length(), "===", lineStart + 3, lineStart + 3);
        }
        int lineEnd = lineStart + line.length();
        return new Edit(lineEnd, lineEnd, "\n===", lineEnd + 4, lineEnd + 4);
    }

    /** The whole lines a selection touches. */
    private record Lines(String text, int firstStart, List<String> lines) {

        static Lines of(String text, int start, int end) {
            int firstStart = text.lastIndexOf('\n', start - 1) + 1;
            // a selection that ends at the start of a line does not take that line
            int lastPosition = end > start && end > 0 && text.charAt(end - 1) == '\n' ? end - 1 : end;
            int lastEnd = text.indexOf('\n', lastPosition);
            if (lastEnd < 0) {
                lastEnd = text.length();
            }
            if (lastEnd < firstStart) {
                lastEnd = firstStart;
            }
            return new Lines(text, firstStart, List.of(text.substring(firstStart, lastEnd).split("\n", -1)));
        }

        int count() {
            return lines.size();
        }

        String text(int i) {
            return lines.get(i);
        }

        int start(int i) {
            int position = firstStart;
            for (int j = 0; j < i; j++) { // positions in the lines
                position += lines.get(j).length() + 1;
            }
            return position;
        }

        /** Where the selection starts in line {@code i}, as a column. */
        int from(int i, int selectionStart) {
            return Math.clamp(selectionStart - start(i), 0, lines.get(i).length());
        }

        int to(int i, int selectionEnd) {
            return Math.clamp(selectionEnd - start(i), 0, lines.get(i).length());
        }

        Edit replaceWith(List<String> changed, int selectionStart, int selectionEnd) {
            int end = start(count() - 1) + lines.getLast().length();
            return new Edit(firstStart, end, String.join("\n", changed), selectionStart, selectionEnd);
        }
    }
}
