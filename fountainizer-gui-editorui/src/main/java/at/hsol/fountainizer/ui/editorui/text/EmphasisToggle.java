package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.ui.editorui.text.EmphasisScanner.Kind;
import at.hsol.fountainizer.ui.editorui.text.EmphasisScanner;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Switches an emphasis on or off for a part of one line (spec, 4.12): the text keeps its characters, only the
 * markup around them changes. A line is seen as its content (all characters that are not markup) and the kinds of
 * emphasis every content character has; the selection is a range of the content, so selecting {@code *test*} or
 * only {@code test} is the same.
 * <p>
 * Fountain cannot nest stars freely: a star delimiter must not touch other stars, except in {@code ***text***}.
 * So a change first edits only the markup of the kind that changes, which keeps the rest of the line as written;
 * if {@link EmphasisScanner} does not read the result as meant, the line is written anew in plain spans.
 */
public final class EmphasisToggle {

    enum Action { ADD, REMOVE }

    /** The new line, and the selection in it: the text that changed, without its markup. */
    record Result(String line, int selectionStart, int selectionEnd) {
    }

    private EmphasisToggle() {
    }

    // ---- Questions ----

    /**
     * Whether every non-blank content character of the range has {@code kind}; false if there is none.
     * {@code start} and {@code end} are positions in the line.
     */
    static boolean has(String line, int start, int end, Kind kind) {
        Model model = Model.of(line);
        int from = model.contentIndexAt(start);
        int to = model.contentIndexAt(end);
        boolean any = false;
        for (int c = from; c < to; c++) { // positions in the line
            if (!Character.isWhitespace(model.content(c))) {
                if (!model.styles.get(c).contains(kind)) {
                    return false;
                }
                any = true;
            }
        }
        return any;
    }

    /** Whether the range has content that is not blank: only then there is something to emphasize. */
    static boolean hasText(String line, int start, int end) {
        Model model = Model.of(line);
        for (int c = model.contentIndexAt(start); c < model.contentIndexAt(end); c++) { // positions in the line
            if (!Character.isWhitespace(model.content(c))) {
                return true;
            }
        }
        return false;
    }

    /**
     * The kinds that apply at a selection, for showing them on the buttons: those of every non-blank character of
     * it, or without selection those of the character before the cursor (after it at the start of the line).
     */
    public static Set<Kind> kindsAt(String line, int start, int end) {
        Model model = Model.of(line);
        int from = model.contentIndexAt(start);
        int to = model.contentIndexAt(end);
        if (from == to) {
            int c = from > 0 ? from - 1 : from;
            return c < model.length() ? EnumSet.copyOf(model.withAll(c)) : EnumSet.noneOf(Kind.class);
        }
        EnumSet<Kind> kinds = EnumSet.allOf(Kind.class);
        boolean any = false;
        for (int c = from; c < to; c++) { // positions in the line
            if (!Character.isWhitespace(model.content(c))) {
                kinds.retainAll(model.styles.get(c));
                any = true;
            }
        }
        return any ? kinds : EnumSet.noneOf(Kind.class);
    }

    // ---- Changes ----

    /** Adds or removes {@code kind} for the content of the range; blanks at its ends stay outside. */
    static Result apply(String line, int start, int end, Kind kind, Action action) {
        Model model = Model.of(line);
        int from = model.contentIndexAt(start);
        int to = model.contentIndexAt(end);
        int first = from;
        int last = to;
        while (first < last && Character.isWhitespace(model.content(first))) { // positions in the line
            first++;
        }
        while (last > first && Character.isWhitespace(model.content(last - 1))) { // positions in the line
            last--;
        }
        // afterwards the text that changed is selected, without the blanks
        return first < last ? change(model, kind, first, last, action, first, last)
                : change(model, kind, first, last, action, from, to);
    }

    /**
     * Without a selection: inside an emphasis of {@code kind} it is removed; else an empty pair is put in and the
     * cursor goes between.
     */
    static Result atCursor(String line, int cursor, Kind kind) {
        Model model = Model.of(line);
        int c = model.contentIndexAt(cursor);
        int inside = c > 0 && model.styles.get(c - 1).contains(kind) ? c - 1
                : c < model.length() && model.styles.get(c).contains(kind) ? c : -1;
        if (inside < 0) {
            String delimiter = delimiter(kind);
            String changed = line.substring(0, cursor) + delimiter + delimiter + line.substring(cursor);
            int between = cursor + delimiter.length();
            return new Result(changed, between, between);
        }
        int first = inside;
        int last = inside + 1;
        while (first > 0 && model.styles.get(first - 1).contains(kind)) { // positions in the line
            first--;
        }
        while (last < model.length() && model.styles.get(last).contains(kind)) { // positions in the line
            last++;
        }
        return change(model, kind, first, last, Action.REMOVE, c, c);
    }

    private static Result change(Model model, Kind kind, int first, int last, Action action, int selectionFrom,
                                 int selectionTo) {
        boolean[] wanted = new boolean[model.length()];
        for (int c = 0; c < model.length(); c++) { // positions in the line
            boolean target = c >= first && c < last;
            wanted[c] = target ? action == Action.ADD : model.styles.get(c).contains(kind);
        }
        if (action == Action.ADD) {
            joinNeighbors(model, wanted, first, last);
        }
        noBlankEnds(model, wanted);
        List<EnumSet<Kind>> intended = new ArrayList<>();
        for (int c = 0; c < model.length(); c++) { // positions in the line
            EnumSet<Kind> kinds = EnumSet.copyOf(model.withAll(c));
            if (wanted[c]) {
                kinds.add(kind);
            } else {
                kinds.remove(kind);
            }
            intended.add(kinds);
        }

        Written written = model.withMarkupOf(kind, wanted);
        if (!model.readsAs(written.line, intended)) {
            written = model.writtenPlain(intended); // the kinds touch in a way Fountain cannot nest
        }
        int start = selectionFrom < model.length() ? written.positions[selectionFrom] : written.line.length();
        int end = selectionTo > selectionFrom ? written.positions[selectionTo - 1] + 1 : start;
        return new Result(written.line, start, end);
    }

    /**
     * An emphasis added next to one of the same kind, with only blanks between, becomes one with it:
     * {@code **a** b **c**} with b made bold is {@code **a b c**}, not {@code **a** **b** **c**}. Only the blanks
     * right before and after the added range; the rest of the line stays as written.
     */
    private static void joinNeighbors(Model model, boolean[] wanted, int first, int last) {
        for (int c = first - 1; c >= 0 && Character.isWhitespace(model.content(c)); c--) { // positions in the line
            wanted[c] = true; // noBlankEnds takes it back if no emphasis comes before
        }
        // positions in the line
        for (int c = last; c < wanted.length && Character.isWhitespace(model.content(c)); c++) {
            wanted[c] = true;
        }
    }

    /** An emphasis must not start or end with a blank: a blank keeps it only between two that have it. */
    private static void noBlankEnds(Model model, boolean[] wanted) {
        for (int c = 0; c < wanted.length; c++) { // positions in the line
            if (wanted[c] && Character.isWhitespace(model.content(c))) {
                int before = c - 1;
                while (before >= 0 && Character.isWhitespace(model.content(before))) { // positions in the line
                    before--;
                }
                int after = c + 1;
                while (after < wanted.length && Character.isWhitespace(model.content(after))) { // positions in the line
                    after++;
                }
                wanted[c] = before >= 0 && after < wanted.length && wanted[before] && wanted[after];
            }
        }
    }

    static String delimiter(Kind kind) {
        return switch (kind) {
            case BOLD -> "**";
            case ITALIC -> "*";
            case UNDERLINE -> "_";
        };
    }

    /** A line written anew, and where each content character went. */
    private record Written(String line, int[] positions) {
    }

    /** One line, split into markup and content. */
    private static final class Model {

        private final String line;
        /** Position in the line of every content character. */
        private final int[] contentPositions;
        /** Emphasis of every content character. */
        private final List<EnumSet<Kind>> styles = new ArrayList<>();
        /** The emphasized ranges of the line, markup included, with their kinds ("***x***" is bold and italic). */
        private final Map<List<Integer>, EnumSet<Kind>> ranges = new LinkedHashMap<>();

        private Model(String line) {
            this.line = line;
            EmphasisScanner.scan(line).forEach(emphasis ->
                    ranges.computeIfAbsent(List.of(emphasis.start(), emphasis.end()), key -> EnumSet.noneOf(Kind.class))
                            .add(emphasis.kind()));
            boolean[] markup = new boolean[line.length()];
            ranges.forEach((range, kinds) -> {
                int width = markupWidth(kinds);
                for (int i = 0; i < width; i++) { // positions in the line
                    markup[range.get(0) + i] = true;
                    markup[range.get(1) - 1 - i] = true;
                }
            });
            List<Integer> positions = new ArrayList<>();
            for (int position = 0; position < line.length(); position++) { // positions in the line
                if (!markup[position]) {
                    positions.add(position);
                    EnumSet<Kind> kinds = EnumSet.noneOf(Kind.class);
                    int at = position;
                    ranges.forEach((range, rangeKinds) -> {
                        if (range.get(0) <= at && at < range.get(1)) {
                            kinds.addAll(rangeKinds);
                        }
                    });
                    styles.add(kinds);
                }
            }
            contentPositions = positions.stream().mapToInt(Integer::intValue).toArray();
        }

        static Model of(String line) {
            return new Model(line);
        }

        int length() {
            return contentPositions.length;
        }

        char content(int c) {
            return line.charAt(contentPositions[c]);
        }

        EnumSet<Kind> withAll(int c) {
            return styles.get(c);
        }

        /** How many content characters lie before {@code position}. */
        int contentIndexAt(int position) {
            int count = 0;
            while (count < contentPositions.length && contentPositions[count] < position) { // positions in the line
                count++;
            }
            return count;
        }

        private static int markupWidth(Set<Kind> kinds) {
            if (kinds.contains(Kind.UNDERLINE)) {
                return 1;
            }
            return (kinds.contains(Kind.BOLD) ? 2 : 0) + (kinds.contains(Kind.ITALIC) ? 1 : 0);
        }

        /** Positions of the markup that belongs to {@code kind}; of "***", bold has two stars and italic one. */
        private boolean[] markupOf(Kind kind) {
            boolean[] markup = new boolean[line.length()];
            ranges.forEach((range, kinds) -> {
                if (kinds.contains(kind)) {
                    int width = kind == Kind.UNDERLINE ? 1 : delimiter(kind).length();
                    for (int i = 0; i < width; i++) { // positions in the line
                        markup[range.get(0) + i] = true;
                        markup[range.get(1) - 1 - i] = true;
                    }
                }
            });
            return markup;
        }

        /** The line with the markup of {@code kind} where {@code wanted} says, everything else as written. */
        Written withMarkupOf(Kind kind, boolean[] wanted) {
            boolean[] old = markupOf(kind);
            String delimiter = delimiter(kind);
            StringBuilder out = new StringBuilder();
            int[] positions = new int[length()];
            int c = 0;
            for (int position = 0; position < line.length(); position++) { // positions in the line
                if (c < length() && contentPositions[c] == position) {
                    if (wanted[c] && (c == 0 || !wanted[c - 1])) {
                        out.append(delimiter);
                    }
                    positions[c] = out.length();
                    out.append(line.charAt(position));
                    if (wanted[c] && (c == length() - 1 || !wanted[c + 1])) {
                        out.append(delimiter);
                    }
                    c++;
                } else if (!old[position]) {
                    out.append(line.charAt(position));
                }
            }
            return new Written(out.toString(), positions);
        }

        /**
         * The content written anew: every run with the same stars gets one delimiter ({@code *}, {@code **} or
         * {@code ***}), underline its own. Runs never start or end with a blank.
         */
        Written writtenPlain(List<EnumSet<Kind>> intended) {
            int[] stars = new int[length()];
            boolean[] underlined = new boolean[length()];
            for (int c = 0; c < length(); c++) { // positions in the line
                EnumSet<Kind> kinds = intended.get(c);
                stars[c] = (kinds.contains(Kind.BOLD) ? 2 : 0) + (kinds.contains(Kind.ITALIC) ? 1 : 0);
                underlined[c] = kinds.contains(Kind.UNDERLINE);
            }
            for (int c = 0; c < length(); c++) { // a blank between two different runs belongs to neither
                if (Character.isWhitespace(content(c))) {
                    int before = neighbor(c, -1);
                    int after = neighbor(c, +1);
                    boolean inside = before >= 0 && after >= 0;
                    stars[c] = inside && stars[before] == stars[after] ? stars[before] : 0;
                    underlined[c] = inside && underlined[before] && underlined[after];
                }
            }
            StringBuilder out = new StringBuilder();
            int[] positions = new int[length()];
            int openStars = 0;
            boolean openUnderline = false;
            for (int c = 0; c < length(); c++) { // positions in the line
                if (stars[c] != openStars) {
                    out.append("*".repeat(openStars));
                }
                if (underlined[c] != openUnderline) {
                    out.append('_');
                    openUnderline = underlined[c];
                }
                if (stars[c] != openStars) {
                    out.append("*".repeat(stars[c]));
                    openStars = stars[c];
                }
                positions[c] = out.length();
                out.append(content(c));
            }
            out.append("*".repeat(openStars));
            if (openUnderline) {
                out.append('_');
            }
            return new Written(out.toString(), positions);
        }

        private int neighbor(int c, int direction) {
            int at = c + direction;
            while (at >= 0 && at < length() && Character.isWhitespace(content(at))) { // positions in the line
                at += direction;
            }
            return at >= 0 && at < length() ? at : -1;
        }

        /** Whether {@code written} has the same content, with the intended emphasis on every non-blank. */
        boolean readsAs(String written, List<EnumSet<Kind>> intended) {
            Model read = Model.of(written);
            if (read.length() != length()) {
                return false;
            }
            for (int c = 0; c < length(); c++) { // positions in the line
                if (read.content(c) != content(c)) {
                    return false;
                }
                if (!Character.isWhitespace(content(c)) && !read.styles.get(c).equals(intended.get(c))) {
                    return false;
                }
            }
            return true;
        }
    }
}
