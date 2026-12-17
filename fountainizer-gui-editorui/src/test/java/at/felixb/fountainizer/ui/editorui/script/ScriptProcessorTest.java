package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * One version of the text gives highlighting and preview page. The preview always has title page and character page,
 * and carries the script that follows the editor's cursor.
 */
class ScriptProcessorTest {

    private static final String SCRIPT = """
            Title: Big Fish

            INT. HOUSE - DAY

            JIM
            Hello.

            ANNA
            Hi.
            """;

    private final ScriptProcessor processor = new ScriptProcessor();

    @Test
    void highlightingCoversTheText() {
        ScriptProcessor.ProcessedScript processed = processor.process(SCRIPT);
        int highlighted = processed.highlighting().stream().mapToInt(StyledSpan::length).sum();
        assertEquals(SCRIPT.length(), highlighted);
    }

    @Test
    void previewShowsTheCharacterDetailsChosen() {
        String text = "Title: X\nFountainizer: characters with traits\n\nINT. HOUSE - DAY\n\nJIM\nHello.\n";
        String file = text + "\n/* Fountainizer: Characters\n\nJIM\nTraits: brave, tired\n*/\n";

        String html = processor.process(text, file).previewHtml(null);

        assertTrue(html.contains("brave, tired"), html);
        org.junit.jupiter.api.Assertions.assertFalse(processor.process(text).previewHtml(null).contains("brave, tired"));
    }

    @Test
    void previewAlwaysHasTitlePageAndCharacterPage() {
        String html = processor.process(SCRIPT).previewHtml(null);
        assertTrue(html.contains("Big Fish"), html);
        int page = html.indexOf("<div class=\"page addedpage\">");
        String heading = Messages.get(MessageKey.CHARACTERS_PAGE_HEADING).toUpperCase(Messages.locale());
        assertTrue(page >= 0 && html.indexOf("<strong>" + heading + "</strong>") > page, html);
        int anna = html.indexOf("<strong>ANNA</strong>");
        assertTrue(anna > page && anna < html.indexOf("<strong>JIM</strong>"), "characters sorted by name: " + html);
    }

    @Test
    void previewLinesCarryTheirEditorLine() {
        String html = processor.process(SCRIPT).previewHtml(null);
        assertTrue(html.contains("data-line=\"2\">INT. HOUSE - DAY</p>"), html);
        // with its take number in front, as in the PDF
        assertTrue(html.contains("data-line=\"4\"><span class=\"line-number\" style=\"right: calc(100% + 32px)\">1</span>JIM</p>"), html);
    }

    @Test
    void previewCarriesTheCursorScriptInsideTheBody() {
        String html = processor.process(SCRIPT).previewHtml(null);
        int followLine = html.indexOf("function fountainizerFollowLine");
        assertTrue(followLine > 0, html);
        assertTrue(followLine < html.lastIndexOf("</body>"), "script must be part of the body");
    }

    @Test
    void emptyText() {
        ScriptProcessor.ProcessedScript processed = processor.process("");
        assertTrue(processed.highlighting().isEmpty());
        assertTrue(processed.previewHtml(null).contains("</html>"));
    }

    /** The editor does not show the block at the end of a script; its options count all the same. */
    @Test
    void theOptionsComeFromTheBlockTheEditorDoesNotShow() {
        String text = "INT. A - DAY\n\nJim sits.\n";
        String file = at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerBlock.join(text,
                java.util.Map.of("Options", "numbered action"), java.util.List.of());
        ScriptProcessor.ProcessedScript processed = new ScriptProcessor().process(text, file);
        // takes are numbered as well: the options do not say "no take numbers"
        assertEquals(java.util.Set.of(at.felixb.fountainizer.core.api.types.LineType.ACTION,
                at.felixb.fountainizer.core.api.types.LineType.CHARACTER), processed.options().numbered());
        assertTrue(processed.previewHtml(null).contains("class=\"line-number\""));
    }

    @Test
    void thePreviewMarksNoCharacters() {
        String file = "INT. A - DAY\n\nJIM\nHi.\n\n/* Fountainizer\nOptions: mark JIM #fff59d\n*/\n";
        var processed = new ScriptProcessor().process("INT. A - DAY\n\nJIM\nHi.\n", file);
        assertEquals(java.util.Set.of("JIM"), processed.options().marks().keySet(), "the script keeps them");
        assertFalse(processed.previewHtml(null).contains("<mark"), "the preview does not show them");
    }
}
