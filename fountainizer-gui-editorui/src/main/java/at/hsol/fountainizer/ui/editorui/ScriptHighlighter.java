package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.parser.FountainParserFactory;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Computes the syntax highlighting of a Fountain script: which CSS style classes every part of the text gets.
 * <p>
 * The type of a line comes from the real parser, so the editor shows exactly what will be printed. On top of that
 * come emphasis ({@link EmphasisScanner}) and block comments ({@code /* ... *}{@code /}).
 * <p>
 * No JavaFX here: the result is a list of {@link StyledSpan}s that the editor turns into RichTextFX style spans.
 */
final class ScriptHighlighter {

    static final String BOLD = "bold";
    static final String ITALIC = "italic";
    static final String UNDERLINE = "underline";
    static final String COMMENT = "comment";

    /** Same rule as the parser's CommentParser: a comment may span lines and must be closed. */
    private static final Pattern BLOCK_COMMENT = Pattern.compile("/\\*[\\s\\S]*?\\*/");

    /**
     * The parser only needs options to sort characters, which highlighting does not use. {@link Options} is abstract
     * so that every printer can add its own settings; the highlighter has none.
     */
    private static final Options NO_PRINTER_OPTIONS = new Options() {
    };

    private final Parser parser = FountainParserFactory.create(NO_PRINTER_OPTIONS);

    /** Style spans covering the whole text, in order. Their lengths add up to {@code text.length()}. */
    List<StyledSpan> highlight(String text) {
        Map<Integer, LineType> lineTypes = lineTypesByLineNr(text);
        boolean[] inComment = commentCharacters(text);

        List<StyledSpan> spans = new ArrayList<>();
        String[] lines = text.split("\n", -1);
        int lineStart = 0;
        for (int lineNr = 0; lineNr < lines.length; lineNr++) {
            String line = lines[lineNr];
            addLineSpans(spans, line, lineTypes.get(lineNr), inComment, lineStart);

            boolean lineBreakFollows = lineNr < lines.length - 1;
            if (lineBreakFollows) {
                addSpan(spans, 1, List.of());
            }
            lineStart += line.length() + 1;
        }
        return spans;
    }

    /** CSS style class of a line type: {@code HEADING} gives {@code "line-heading"}. */
    static String styleClassOf(LineType type) {
        return "line-" + type.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    /** Line types by line number in the text ({@link Line#getLineNr()}, counted from 0). */
    private Map<Integer, LineType> lineTypesByLineNr(String text) {
        Map<Integer, LineType> types = new HashMap<>();
        for (Line line : parser.parse(text).content()) {
            if (line.getLineType() != null) {
                types.put(line.getLineNr(), line.getLineType());
            }
        }
        return types;
    }

    private static boolean[] commentCharacters(String text) {
        boolean[] inComment = new boolean[text.length()];
        Matcher m = BLOCK_COMMENT.matcher(text);
        while (m.find()) {
            Arrays.fill(inComment, m.start(), m.end(), true);
        }
        return inComment;
    }

    /** Splits one line into spans wherever its styles change. */
    private static void addLineSpans(List<StyledSpan> spans, String line, LineType type, boolean[] inComment,
                                     int lineStart) {
        if (line.isEmpty()) {
            return;
        }
        List<String> lineStyles = type == null ? List.of() : List.of(styleClassOf(type));
        List<EmphasisScanner.Emphasis> emphases = EmphasisScanner.scan(line);

        // most lines have neither emphasis nor comments: one span for the whole line
        boolean lineHasComment = containsTrue(inComment, lineStart, lineStart + line.length());
        if (emphases.isEmpty() && !lineHasComment) {
            addSpan(spans, line.length(), lineStyles);
            return;
        }

        for (int i = 0; i < line.length(); i++) {
            List<String> styles = new ArrayList<>(lineStyles);
            for (EmphasisScanner.Emphasis emphasis : emphases) {
                if (i >= emphasis.start() && i < emphasis.end()) {
                    styles.add(styleClassOf(emphasis.kind()));
                }
            }
            if (inComment[lineStart + i]) {
                styles.add(COMMENT);
            }
            addSpan(spans, 1, styles);
        }
    }

    private static boolean containsTrue(boolean[] values, int from, int to) {
        for (int i = from; i < to; i++) {
            if (values[i]) {
                return true;
            }
        }
        return false;
    }

    private static String styleClassOf(EmphasisScanner.Kind kind) {
        return switch (kind) {
            case BOLD -> BOLD;
            case ITALIC -> ITALIC;
            case UNDERLINE -> UNDERLINE;
        };
    }

    /** Adds a span, or makes the last span longer if it has the same styles. */
    private static void addSpan(List<StyledSpan> spans, int length, List<String> styles) {
        int last = spans.size() - 1;
        if (last >= 0 && spans.get(last).styles().equals(styles)) {
            spans.set(last, new StyledSpan(spans.get(last).length() + length, styles));
        } else {
            spans.add(new StyledSpan(length, List.copyOf(styles)));
        }
    }
}
