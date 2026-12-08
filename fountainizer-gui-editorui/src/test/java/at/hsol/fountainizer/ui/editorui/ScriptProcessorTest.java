package at.hsol.fountainizer.ui.editorui;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
    void previewAlwaysHasTitlePageAndCharacterPage() {
        String html = processor.process(SCRIPT).previewHtml();
        assertTrue(html.contains("Big Fish"), html);
        assertTrue(html.contains("<h1 class=\"characterpage_heading\">"), html);
        assertTrue(html.indexOf("<td>ANNA</td>") < html.indexOf("<td>JIM</td>"), "characters sorted by name: " + html);
    }

    @Test
    void previewLinesCarryTheirEditorLine() {
        String html = processor.process(SCRIPT).previewHtml();
        assertTrue(html.contains("data-line=\"2\">INT. HOUSE - DAY</p>"), html);
        // with its take number in front, as in the PDF
        assertTrue(html.contains("data-line=\"4\"><span class=\"take-number\">1</span>JIM</p>"), html);
    }

    @Test
    void previewCarriesTheCursorScriptInsideTheBody() {
        String html = processor.process(SCRIPT).previewHtml();
        int followLine = html.indexOf("function fountainizerFollowLine");
        assertTrue(followLine > 0, html);
        assertTrue(followLine < html.lastIndexOf("</body>"), "script must be part of the body");
    }

    @Test
    void emptyText() {
        ScriptProcessor.ProcessedScript processed = processor.process("");
        assertTrue(processed.highlighting().isEmpty());
        assertTrue(processed.previewHtml().contains("</html>"));
    }
}
