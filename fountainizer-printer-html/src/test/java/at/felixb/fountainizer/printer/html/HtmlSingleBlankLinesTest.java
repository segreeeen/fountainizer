package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** With single blank lines chosen, empty lines that follow one another are printed as one. */
class HtmlSingleBlankLinesTest {

    private static int emptyLines(boolean single, Object... typesAndTexts) {
        List<HtmlLineNrTest.StubLine> lines = new ArrayList<>();
        for (int i = 0; i < typesAndTexts.length; i += 2) {
            lines.add(new HtmlLineNrTest.StubLine((LineType) typesAndTexts[i], i / 2, (String) typesAndTexts[i + 1],
                    lines));
        }
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setSingleBlankLines(single);
        String html = new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlLineNrTest.StubContent(lines, Map.of())));
        return html.split("class=\"empty\"", -1).length - 1;
    }

    @Test
    void emptyLinesInARowBecomeOne() {
        Object[] script = {LineType.ACTION, "Jim.", LineType.EMPTY, "", LineType.EMPTY, "", LineType.EMPTY, "",
                LineType.ACTION, "Ann.", LineType.EMPTY, "", LineType.ACTION, "Bob."};
        assertEquals(4, emptyLines(false, script));
        assertEquals(2, emptyLines(true, script));
    }

    @Test
    void aCommentKeepsTheEmptyLinesAroundItApart() {
        assertEquals(2, emptyLines(true, LineType.ACTION, "Jim.", LineType.EMPTY, "", LineType.COMMENT, "old",
                LineType.EMPTY, "", LineType.ACTION, "Ann."));
    }
}
