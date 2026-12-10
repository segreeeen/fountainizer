package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.editor.StyledSpan;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Finding text in a script (spec, 4.30): what is searched for, as written (no patterns), case ignored unless asked,
 * whole words only if asked, and only in some Fountain elements if any are chosen.
 */
public final class TextSearch {

    private TextSearch() {
    }

    /** The Fountain elements a search can be kept to, with the line types they are. */
    public enum Element {
        HEADING(MessageKey.FIND_ELEMENT_HEADING, LineType.HEADING),
        CHARACTER(MessageKey.FIND_ELEMENT_CHARACTER, LineType.CHARACTER),
        DIALOGUE(MessageKey.FIND_ELEMENT_DIALOGUE, LineType.DIALOGUE),
        PARENTHETICAL(MessageKey.FIND_ELEMENT_PARENTHETICAL, LineType.PARENTHETICAL),
        ACTION(MessageKey.FIND_ELEMENT_ACTION, LineType.ACTION),
        TRANSITION(MessageKey.FIND_ELEMENT_TRANSITION, LineType.TRANSITION),
        CENTERED(MessageKey.FIND_ELEMENT_CENTERED, LineType.CENTERED),
        LYRICS(MessageKey.FIND_ELEMENT_LYRICS, LineType.LYRICS),
        TITLE_PAGE(MessageKey.FIND_ELEMENT_TITLE_PAGE, LineType.TITLEPAGE, LineType.TITLEPAGE_TITLE,
                LineType.TITLEPAGE_CENTERED, LineType.TITLEPAGE_LEFT, LineType.TITLEPAGE_RIGHT);

        private final MessageKey messageKey;
        private final Set<LineType> types;

        Element(MessageKey messageKey, LineType first, LineType... more) {
            this.messageKey = messageKey;
            this.types = EnumSet.of(first, more);
        }

        Set<LineType> types() {
            return types;
        }

        public MessageKey messageKey() {
            return messageKey;
        }
    }

    /**
     * What to search for.
     *
     * @param text          as written; empty finds nothing
     * @param caseSensitive whether "Will" and "WILL" differ
     * @param wholeWords    whether only whole words count: "Will" does not find "William"
     * @param elements      only in these; none: everywhere
     */
    public record Query(String text, boolean caseSensitive, boolean wholeWords, Set<Element> elements) {
    }

    /** A place found: from {@code start} to {@code end} (exclusive) in the text. */
    public record Match(int start, int end) {
    }

    /** All places of {@code query} in {@code text}, in their order; {@code lineTypes} for the elements. */
    public static List<Match> find(String text, Query query, Map<Integer, LineType> lineTypes) {
        List<Match> matches = new ArrayList<>();
        if (query.text().isEmpty()) {
            return matches;
        }
        Set<LineType> wanted = EnumSet.noneOf(LineType.class);
        query.elements().forEach(element -> wanted.addAll(element.types()));
        Matcher matcher = pattern(query).matcher(text);
        int line = 0;
        int lineChecked = 0; // the text up to here has been counted into line
        while (matcher.find()) { // positions in the text
            if (matcher.end() == matcher.start()) {
                continue;
            }
            for (; lineChecked < matcher.start(); lineChecked++) { // positions in the text
                if (text.charAt(lineChecked) == '\n') {
                    line++;
                }
            }
            if (wanted.isEmpty() || wanted.contains(lineTypes.get(line))) {
                matches.add(new Match(matcher.start(), matcher.end()));
            }
        }
        return matches;
    }

    private static Pattern pattern(Query query) {
        String quoted = Pattern.quote(query.text());
        if (query.wholeWords()) { // no letter, digit or underscore right before or after
            quoted = "(?<![\\p{L}\\p{N}_])" + quoted + "(?![\\p{L}\\p{N}_])";
        }
        return Pattern.compile(quoted, query.caseSensitive() ? 0 : Pattern.CASE_INSENSITIVE | Pattern.UNICODE_CASE);
    }

    /** Which match to show for a cursor at {@code position}: the first one starting there or after; wraps. */
    public static int nextFrom(List<Match> matches, int position) {
        return IntStream.range(0, matches.size()).filter(i -> matches.get(i).start() >= position).findFirst()
                .orElse(matches.isEmpty() ? -1 : 0);
    }

    /** Which match is before {@code position}: the last one ending there or before; wraps. */
    public static int previousFrom(List<Match> matches, int position) {
        return IntStream.iterate(matches.size() - 1, i -> i >= 0, i -> i - 1)
                .filter(i -> matches.get(i).end() <= position).findFirst()
                .orElse(matches.size() - 1);
    }

    /** The text with every match replaced by {@code replacement}. */
    static String replaceAll(String text, List<Match> matches, String replacement) {
        StringBuilder replaced = new StringBuilder(text.length());
        int from = 0;
        for (Match match : matches) { // positions in the text
            replaced.append(text, from, match.start()).append(replacement);
            from = match.end();
        }
        return replaced.append(text, from, text.length()).toString();
    }

    /**
     * The highlighting with the matches marked: every match gets the style class {@code find-match}, the current one
     * also {@code find-current}. The spans are cut where a match starts or ends; they must cover the whole text.
     */
    public static List<StyledSpan> marked(List<StyledSpan> spans, List<Match> matches, int current) {
        return marked(spans, matches, current, "find-match", "find-current");
    }

    /** As {@link #marked(List, List, int)}, with other style classes for the places and the current one. */
    public static List<StyledSpan> marked(List<StyledSpan> spans, List<Match> matches, int current, String styleClass,
                                   String currentClass) {
        if (matches.isEmpty()) {
            return spans;
        }
        List<StyledSpan> marked = new ArrayList<>(spans.size() + 2 * matches.size());
        int position = 0;
        int match = 0;
        for (StyledSpan span : spans) { // positions in the text
            int spanEnd = position + span.length();
            while (position < spanEnd) { // positions in the text
                while (match < matches.size() && matches.get(match).end() <= position) { // positions in the text
                    match++;
                }
                Match next = match < matches.size() ? matches.get(match) : null;
                int pieceEnd;
                List<String> styles = span.styles();
                if (next == null || next.start() >= spanEnd) {
                    pieceEnd = spanEnd;
                } else if (next.start() > position) {
                    pieceEnd = next.start();
                } else {
                    pieceEnd = Math.min(next.end(), spanEnd);
                    styles = new ArrayList<>(styles);
                    styles.add(styleClass);
                    if (match == current) {
                        styles.add(currentClass);
                    }
                    styles = List.copyOf(styles);
                }
                marked.add(new StyledSpan(pieceEnd - position, styles));
                position = pieceEnd;
            }
        }
        return marked;
    }
}
