package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.Parser;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.extension.Extensions;
import at.felixb.fountainizer.ui.editorui.editor.ScriptHighlighter;
import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerDialect;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Highlighting uses the parser's line types, adds emphasis and comments, and always covers the whole text. */
class ScriptHighlighterTest {

    private final ScriptHighlighter highlighter = new ScriptHighlighter();

    private List<StyledSpan> highlight(String text) {
        Parser parser = FountainParserFactory.create(FountainizerDialect.INSTANCE, java.util.List.of());
        return highlighter.highlight(text, parser.parse(text).content());
    }

    /** The style classes of the character at {@code index}. */
    private static List<String> stylesAt(List<StyledSpan> spans, int index) {
        int start = 0;
        for (StyledSpan span : spans) {
            if (index < start + span.length()) {
                return span.styles();
            }
            start += span.length();
        }
        throw new IndexOutOfBoundsException(index);
    }

    private static int totalLength(List<StyledSpan> spans) {
        return spans.stream().mapToInt(StyledSpan::length).sum();
    }

    @Test
    void theMarksOfSectionsSynopsesAndForcedActionAreDimmed() {
        String text = "## Arrival\n\n= Jim comes home.\n\n!JIM\n";
        List<StyledSpan> spans = highlight(text);
        assertEquals(List.of("line-section", "line-mark"), stylesAt(spans, 1));
        assertEquals(List.of("line-section"), stylesAt(spans, 3));
        assertEquals(List.of("line-synopsis", "line-mark"), stylesAt(spans, 12));
        assertEquals(List.of("line-synopsis"), stylesAt(spans, 14));
        assertEquals(List.of("line-action", "line-mark"), stylesAt(spans, 31));
        assertEquals(List.of("line-action"), stylesAt(spans, 32));
    }

    @Test
    void lineTypesComeFromTheParser() {
        String text = """
                INT. HOUSE - DAY

                Jim enters.

                JIM
                (quietly)
                Hello.

                CUT TO:

                EXT. GARDEN - NIGHT
                """;
        List<StyledSpan> spans = highlight(text);

        assertEquals(List.of("line-heading"), stylesAt(spans, text.indexOf("HOUSE")));
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("enters")));
        assertEquals(List.of("line-character"), stylesAt(spans, text.indexOf("JIM\n")));
        assertEquals(List.of("line-parenthetical"), stylesAt(spans, text.indexOf("quietly")));
        assertEquals(List.of("line-dialogue"), stylesAt(spans, text.indexOf("Hello")));
        assertEquals(List.of("line-transition"), stylesAt(spans, text.indexOf("CUT")));
    }

    @Test
    void emptyLinesAtTheStartKeepTheLineNumbers() {
        String text = "\n\nINT. HOUSE - DAY\n\nJim enters.";
        List<StyledSpan> spans = highlight(text);

        assertEquals(List.of("line-heading"), stylesAt(spans, text.indexOf("HOUSE")));
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("enters")));
    }

    @Test
    void titlePage() {
        String text = "Title: Big Fish\nAuthor: John August\n\nINT. HOUSE - DAY";
        List<StyledSpan> spans = highlight(text);

        assertEquals(List.of("line-titlepage-title"), stylesAt(spans, text.indexOf("Big")));
        assertEquals(List.of("line-titlepage-centered"), stylesAt(spans, text.indexOf("John")));
        assertEquals(List.of("line-heading"), stylesAt(spans, text.indexOf("HOUSE")));
    }

    @Test
    void emphasisAddsToTheLineType() {
        String text = "Jim is *very* **angry**.";
        List<StyledSpan> spans = highlight(text);

        assertEquals(List.of("line-action", "italic"), stylesAt(spans, text.indexOf("*very")));
        assertEquals(List.of("line-action", "italic"), stylesAt(spans, text.indexOf("very")));
        assertEquals(List.of("line-action", "bold"), stylesAt(spans, text.indexOf("angry")));
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("is")));
    }

    @Test
    void blockCommentsOverSeveralLines() {
        String text = "Jim enters. /* a note\nstill the note */ He sits.";
        List<StyledSpan> spans = highlight(text);

        // both lines keep text outside the comment, so the parser types them as action
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("enters")));
        assertEquals(List.of("line-action", "comment"), stylesAt(spans, text.indexOf("a note")));
        assertEquals(List.of("line-action", "comment"), stylesAt(spans, text.indexOf("still")));
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("sits")));
    }

    @Test
    void lineWithOnlyACommentIsACommentLine() {
        String text = "Jim enters.\n/* boneyard */\nHe sits.";
        List<StyledSpan> spans = highlight(text);

        assertEquals(List.of("line-comment", "comment"), stylesAt(spans, text.indexOf("boneyard")));
    }

    @Test
    void notesAreCommentsToo() {
        String text = "Jim enters. [[shorter?]] He sits.\n\nAn open [[ is text.";
        List<StyledSpan> spans = highlight(text);

        assertEquals(List.of("line-action", "comment"), stylesAt(spans, text.indexOf("shorter")));
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("sits")));
        assertEquals(List.of("line-action"), stylesAt(spans, text.indexOf("is text")));
    }

    @Test
    void spansCoverTheWholeText() {
        for (String text : List.of("", "\n", "a", "INT. HOUSE - DAY\n\n", "\n\n\nJIM\nHi.\n\n\n", "/* open")) {
            assertEquals(text.length(), totalLength(highlight(text)), () -> "text: " + text);
        }
    }

    @Test
    void neighboringCharactersWithTheSameStylesShareOneSpan() {
        List<StyledSpan> spans = highlight("Jim enters.");
        assertEquals(List.of(new StyledSpan(11, List.of("line-action"))), spans);
    }

    @Test
    void markupOfParserExtensionsHasItsClassAndTheEmphasisItIsPrintedWith() {
        InlineMarkup direction = Extensions.markup("radio.direction", "{{", "}}", InlineMarkup.Style.ITALIC);
        InlineMarkup aside = Extensions.markup("radio.aside", "<<", ">>", InlineMarkup.Style.HIDDEN);
        InlineMarkup loud = Extensions.markup("radio.loud", "^^", "^^", InlineMarkup.Style.UPPERCASE);
        String text = "Anna {{slowly}} <<cut?>> ^^now^^ [[a <<b>>]]";
        Parser parser = FountainParserFactory.create(FountainizerDialect.INSTANCE, java.util.List.of());
        List<StyledSpan> spans = highlighter.highlight(text, parser.parse(text).content(),
                List.of(direction, aside, loud));

        assertEquals(text.length(), totalLength(spans));
        assertEquals(List.of("line-action"), stylesAt(spans, 0));
        assertEquals(List.of("line-action", "italic", "markup-custom-radio_direction"), stylesAt(spans, 5));
        assertEquals(List.of("line-action", "italic", "markup-custom-radio_direction"), stylesAt(spans, 13));
        assertEquals(List.of("line-action", "comment", "markup-custom-radio_aside"), stylesAt(spans, 16));
        assertEquals(List.of("line-action", "markup-custom-radio_loud"), stylesAt(spans, 25));
        // hidden markup in a note: the class of a note only once
        assertEquals(List.of("line-action", "comment", "markup-custom-radio_aside"),
                stylesAt(spans, text.indexOf("<<b>>")));
    }

    @Test
    void theNumberOfASceneIsDimmed() {
        String text = "INT. HOUSE - DAY #12A#\n\nJim sits. #1#\n";
        List<StyledSpan> spans = highlight(text);
        assertEquals(text.length(), totalLength(spans));
        assertFalse(stylesAt(spans, text.indexOf("DAY")).contains(ScriptHighlighter.SCENE_NUMBER));
        assertTrue(stylesAt(spans, text.indexOf('#')).contains(ScriptHighlighter.SCENE_NUMBER));
        assertTrue(stylesAt(spans, text.indexOf("12A")).contains("line-heading"));
        assertFalse(stylesAt(spans, text.indexOf("#1#")).contains(ScriptHighlighter.SCENE_NUMBER), "not in action");
    }
}
