package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Finding text in a script (spec, 4.30): what is searched for, as written (no patterns), case ignored unless asked,
 * whole words only if asked, and only in some Fountain elements if any are chosen.
 */
final class TextSearch {

    private TextSearch() {
    }

    /** The Fountain elements a search can be kept to, with the line types they are. */
    enum Element {
        HEADING(LineType.HEADING),
        CHARACTER(LineType.CHARACTER),
        DIALOGUE(LineType.DIALOGUE),
        PARENTHETICAL(LineType.PARENTHETICAL),
        ACTION(LineType.ACTION),
        TRANSITION(LineType.TRANSITION),
        CENTERED(LineType.CENTERED),
        LYRICS(LineType.LYRICS),
        TITLE_PAGE(LineType.TITLEPAGE, LineType.TITLEPAGE_TITLE, LineType.TITLEPAGE_CENTERED,
                LineType.TITLEPAGE_LEFT, LineType.TITLEPAGE_RIGHT);

        private final Set<LineType> types;

        Element(LineType first, LineType... more) {
            this.types = EnumSet.of(first, more);
        }

        Set<LineType> types() {
            return types;
        }

        /** {@code TITLE_PAGE} is {@code find.element.titlePage}. */
        String messageKey() {
            String[] words = name().toLowerCase(java.util.Locale.ROOT).split("_");
            StringBuilder key = new StringBuilder("find.element.").append(words[0]);
            for (int i = 1; i < words.length; i++) {
                key.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
            }
            return key.toString();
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
    record Query(String text, boolean caseSensitive, boolean wholeWords, Set<Element> elements) {
    }

    /** A place found: from {@code start} to {@code end} (exclusive) in the text. */
    record Match(int start, int end) {
    }

    /** Line types by line of the text, from 0 ({@link Line#getLineNr()}). */
    static Map<Integer, LineType> lineTypes(Content parsed) {
        Map<Integer, LineType> types = new HashMap<>();
        for (Line line : parsed) {
            if (line.getLineType() != null) {
                types.put(line.getLineNr(), line.getLineType());
            }
        }
        return types;
    }

    /** All places of {@code query} in {@code text}, in their order; {@code lineTypes} for the elements. */
    static List<Match> find(String text, Query query, Map<Integer, LineType> lineTypes) {
        List<Match> matches = new ArrayList<>();
        if (query.text().isEmpty()) {
            return matches;
        }
        Set<LineType> wanted = EnumSet.noneOf(LineType.class);
        query.elements().forEach(element -> wanted.addAll(element.types()));
        Matcher matcher = pattern(query).matcher(text);
        int line = 0;
        int lineChecked = 0; // the text up to here has been counted into line
        while (matcher.find()) {
            if (matcher.end() == matcher.start()) {
                continue;
            }
            for (; lineChecked < matcher.start(); lineChecked++) {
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
    static int nextFrom(List<Match> matches, int position) {
        for (int i = 0; i < matches.size(); i++) {
            if (matches.get(i).start() >= position) {
                return i;
            }
        }
        return matches.isEmpty() ? -1 : 0;
    }

    /** Which match is before {@code position}: the last one ending there or before; wraps. */
    static int previousFrom(List<Match> matches, int position) {
        for (int i = matches.size() - 1; i >= 0; i--) {
            if (matches.get(i).end() <= position) {
                return i;
            }
        }
        return matches.size() - 1;
    }

    /** The text with every match replaced by {@code replacement}. */
    static String replaceAll(String text, List<Match> matches, String replacement) {
        StringBuilder replaced = new StringBuilder(text.length());
        int from = 0;
        for (Match match : matches) {
            replaced.append(text, from, match.start()).append(replacement);
            from = match.end();
        }
        return replaced.append(text, from, text.length()).toString();
    }

    /**
     * The highlighting with the matches marked: every match gets the style class {@code find-match}, the current one
     * also {@code find-current}. The spans are cut where a match starts or ends; they must cover the whole text.
     */
    static List<StyledSpan> marked(List<StyledSpan> spans, List<Match> matches, int current) {
        return marked(spans, matches, current, "find-match", "find-current");
    }

    /** As {@link #marked(List, List, int)}, with other style classes for the places and the current one. */
    static List<StyledSpan> marked(List<StyledSpan> spans, List<Match> matches, int current, String styleClass,
                                   String currentClass) {
        if (matches.isEmpty()) {
            return spans;
        }
        List<StyledSpan> marked = new ArrayList<>(spans.size() + 2 * matches.size());
        int position = 0;
        int match = 0;
        for (StyledSpan span : spans) {
            int spanEnd = position + span.length();
            while (position < spanEnd) {
                while (match < matches.size() && matches.get(match).end() <= position) {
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
