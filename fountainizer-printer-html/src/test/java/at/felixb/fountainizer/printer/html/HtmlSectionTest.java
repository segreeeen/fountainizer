package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;

/** Sections and synopses are not printed and leave no gap of their own, as in the PDF. */
class HtmlSectionTest {

    private static String print(Object... typesAndTexts) {
        List<HtmlLineNrTest.StubLine> lines = new ArrayList<>();
        for (int i = 0; i < typesAndTexts.length; i += 2) {
            lines.add(new HtmlLineNrTest.StubLine((LineType) typesAndTexts[i], i / 2, (String) typesAndTexts[i + 1],
                    lines));
        }
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        return new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlLineNrTest.StubContent(lines, Map.of())));
    }

    private static int emptyLines(String html) {
        return html.split("class=\"empty\"", -1).length - 1;
    }

    @Test
    void theyAreNotPrinted() {
        String html = print(LineType.SECTION, "Act 1", LineType.SYNOPSIS, "Jim comes home.", LineType.ACTION, "Jim.");
        assertFalse(html.contains("Act 1"), html);
        assertFalse(html.contains("Jim comes home."), html);
    }

    @Test
    void theEmptyLinesAfterThemGoWhereAnEmptyLineCameBefore() {
        assertEquals(1, emptyLines(print(LineType.ACTION, "Jim.", LineType.EMPTY, "", LineType.SECTION, "Act 1",
                LineType.EMPTY, "", LineType.SYNOPSIS, "About", LineType.EMPTY, "", LineType.ACTION, "Ann.")));
        assertEquals(0, emptyLines(print(LineType.SECTION, "Act 1", LineType.EMPTY, "", LineType.ACTION, "Jim.")));
    }

    @Test
    void anEmptyLineAfterThemStaysWhereTextCameBefore() {
        assertEquals(1, emptyLines(print(LineType.ACTION, "Jim.", LineType.SYNOPSIS, "About", LineType.EMPTY, "",
                LineType.ACTION, "Ann.")));
    }
}
