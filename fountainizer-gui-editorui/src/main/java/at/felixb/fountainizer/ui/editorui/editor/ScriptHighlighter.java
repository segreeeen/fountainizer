package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;
import at.felixb.fountainizer.ui.editorui.text.EmphasisScanner;
import at.felixb.fountainizer.ui.editorui.text.MarkupScanner;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Pattern;

/**
 * Computes the syntax highlighting of a Fountain script: which CSS style classes every part of the text gets.
 * <p>
 * The type of a line comes from the parser's result, so the editor shows exactly what will be printed. On top of that
 * come emphasis ({@link EmphasisScanner}), the markup of parser extensions ({@link MarkupScanner}) and block comments
 * ({@code /* ... *}{@code /}).
 * <p>
 * No JavaFX here: the result is a list of {@link StyledSpan}s that the editor turns into RichTextFX style spans.
 */
public final class ScriptHighlighter {

    static final String BOLD = "bold";
    static final String ITALIC = "italic";
    static final String UNDERLINE = "underline";
    static final String COMMENT = "comment";
    /** The style of the number at the end of a scene heading: shown dimmed, as it is printed beside the heading. */
    static final String SCENE_NUMBER = "scene-number";
    /** The marks at the start of a section, a synopsis and forced action ({@code ##}, {@code =}, {@code !}). */
    static final String LINE_MARK = "line-mark";

    /**
     * Same rule as the parser's CommentParser: boneyard and notes are not printed. Both must be closed; boneyard may
     * span lines, a note may too, but not an empty line.
     */
    private static final Pattern BLOCK_COMMENT = Pattern.compile(
            "/\\*[\\s\\S]*?\\*/|\\[\\[(?:(?!\\n[ \\t]*\\n)[\\s\\S])*?]]");

    /**
     * Style spans covering the whole text, in order. Their lengths add up to {@code text.length()}.
     *
     * @param parsed the parser's result for exactly this text
     */
    public List<StyledSpan> highlight(String text, Content parsed) {
        return highlight(text, parsed, List.of());
    }

    /**
     * Style spans covering the whole text, in order, with the markup of parser extensions. Their lengths add up to
     * {@code text.length()}.
     *
     * @param parsed  the parser's result for exactly this text
     * @param markups the markup of the extensions it was parsed with, in the order the parser tries them
     */
    public List<StyledSpan> highlight(String text, Content parsed, List<InlineMarkup> markups) {
        Map<Integer, String> lineClasses = lineClasses(parsed);
        Map<Integer, String> sceneNumbers = sceneNumbers(parsed);
        boolean[] inComment = commentCharacters(text);

        List<StyledSpan> spans = new ArrayList<>();
        String[] lines = text.split("\n", -1);
        int lineStart = 0;
        for (int lineNr = 0; lineNr < lines.length; lineNr++) { // positions in the text
            String line = lines[lineNr];
            addLineSpans(spans, line, lineClasses.get(lineNr), sceneNumberStart(line, sceneNumbers.get(lineNr)),
                    inComment, lineStart, markups);

            boolean lineBreakFollows = lineNr < lines.length - 1;
            if (lineBreakFollows) {
                addSpan(spans, 1, List.of());
            }
            lineStart += line.length() + 1;
        }
        return spans;
    }

    /**
     * The style class of every line with a type, by its place in the text: by the type of its parser extension for
     * the lines of such a type, else by its line type.
     */
    private static Map<Integer, String> lineClasses(Content parsed) {
        Map<Integer, String> classes = new HashMap<>();
        for (Line line : parsed) {
            if (line.getLineType() != null) {
                classes.put(line.getLineNr(), CustomTypeStyles.typeOf(line).map(CustomTypeStyles::lineClass)
                        .orElseGet(() -> styleClassOf(line.getLineType())));
            }
        }
        return classes;
    }

    /** The numbers written at the end of scene headings, as the parser read them, by the place of their line. */
    private static Map<Integer, String> sceneNumbers(Content parsed) {
        Map<Integer, String> numbers = new HashMap<>();
        for (Line line : parsed) {
            if (line.getLineType() == LineType.HEADING) {
                line.getSceneNumber().ifPresent(number -> numbers.put(line.getLineNr(), number));
            }
        }
        return numbers;
    }

    /** CSS style class of a line type: {@code HEADING} gives {@code "line-heading"}. */
    static String styleClassOf(LineType type) {
        return "line-" + type.name().toLowerCase(Locale.ROOT).replace('_', '-');
    }

    private static boolean[] commentCharacters(String text) {
        boolean[] inComment = new boolean[text.length()];
        BLOCK_COMMENT.matcher(text).results()
                .forEach(match -> Arrays.fill(inComment, match.start(), match.end(), true));
        return inComment;
    }

    /** Splits one line into spans wherever its styles change. */
    private static void addLineSpans(List<StyledSpan> spans, String line, String lineClass, int sceneNumberAt,
                                     boolean[] inComment, int lineStart, List<InlineMarkup> markups) {
        if (line.isEmpty()) {
            return;
        }
        List<String> lineStyles = lineClass == null ? List.of() : List.of(lineClass);
        List<EmphasisScanner.Emphasis> emphases = EmphasisScanner.scan(line);
        List<MarkupScanner.Markup> inMarkup = MarkupScanner.scan(line, markups);
        int markEnd = markEnd(line, lineClass);

        // most lines have neither emphasis, markup nor comments: one span for the whole line
        boolean lineHasComment = containsTrue(inComment, lineStart, lineStart + line.length());
        if (emphases.isEmpty() && inMarkup.isEmpty() && !lineHasComment && sceneNumberAt < 0
                && markEnd == 0) {
            addSpan(spans, line.length(), lineStyles);
            return;
        }

        for (int i = 0; i < line.length(); i++) { // positions in the text
            List<String> styles = new ArrayList<>(lineStyles);
            for (EmphasisScanner.Emphasis emphasis : emphases) { // a loop: at the position i of the line
                if (i >= emphasis.start() && i < emphasis.end()) {
                    styles.add(styleClassOf(emphasis.kind()));
                }
            }
            for (MarkupScanner.Markup markup : inMarkup) { // a loop: at the position i of the line
                if (i >= markup.start() && i < markup.end()) {
                    addAll(styles, stylesOf(markup.markup()));
                }
            }
            if (inComment[lineStart + i]) {
                addAll(styles, List.of(COMMENT));
            }
            if (sceneNumberAt >= 0 && i >= sceneNumberAt) {
                styles.add(SCENE_NUMBER);
            }
            if (i < markEnd) {
                styles.add(LINE_MARK);
            }
            addSpan(spans, 1, styles);
        }
    }

    /**
     * Where the scene number {@code number} begins at the end of the heading {@code line} ({@code #12A#}, the first
     * #); -1 if the heading has no number written, {@code number} null.
     */
    static int sceneNumberStart(String line, String number) {
        return number == null ? -1 : line.lastIndexOf("#" + number + "#");
    }

    /**
     * Where the marks at the start of {@code line} end, as the parser reads them: the {@code #} of a section, the
     * {@code =} of a synopsis, the {@code !} of forced action, each with the spaces before it; 0 for other lines.
     */
    static int markEnd(String line, String lineClass) {
        String text = line.stripLeading();
        int indent = line.length() - text.length();
        if ("line-section".equals(lineClass)) {
            int marks = 0;
            while (marks < text.length() && text.charAt(marks) == '#') {
                marks++;
            }
            return indent + marks;
        }
        boolean marked = "line-synopsis".equals(lineClass) && text.startsWith("=")
                || "line-action".equals(lineClass) && text.startsWith("!");
        return marked ? indent + 1 : 0;
    }

    private static boolean containsTrue(boolean[] values, int from, int to) {
        for (int i = from; i < to; i++) { // positions in the text
            if (values[i]) {
                return true;
            }
        }
        return false;
    }

    /**
     * The classes of the text of {@code markup}: its own, for its color, and the emphasis it is printed with; hidden
     * markup looks like a note. Text in capitals keeps its letters, as the editor shows the text as written.
     */
    static List<String> stylesOf(InlineMarkup markup) {
        String style = switch (markup.style()) {
            case BOLD -> BOLD;
            case ITALIC -> ITALIC;
            case UNDERLINED -> UNDERLINE;
            case HIDDEN -> COMMENT;
            case UPPERCASE -> null;
        };
        return style == null ? List.of(CustomTypeStyles.markupClass(markup))
                : List.of(style, CustomTypeStyles.markupClass(markup));
    }

    /** Adds those of {@code more} that {@code styles} does not have yet. */
    private static void addAll(List<String> styles, List<String> more) {
        more.stream().filter(style -> !styles.contains(style)).forEach(styles::add);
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
