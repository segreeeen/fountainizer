package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Take numbers, page numbers and the highlighted character, as the PDF prints them. */
class HtmlOptionsTest {

    private static String print(Consumer<HtmlOptions> setOptions) {
        List<HtmlLineNrTest.StubLine> lines = new ArrayList<>();
        lines.add(new HtmlLineNrTest.StubLine(LineType.CHARACTER, 0, "KÖNIG (V.O.)", lines));
        lines.add(new HtmlLineNrTest.StubLine(LineType.DIALOGUE, 1, "Hallo.", lines));
        lines.add(new HtmlLineNrTest.StubLine(LineType.EMPTY, 2, "", lines));
        lines.add(new HtmlLineNrTest.StubLine(LineType.CHARACTER, 3, "WACHE", lines));
        lines.add(new HtmlLineNrTest.StubLine(LineType.DIALOGUE, 4, "Ja.", lines));
        HtmlOptions options = new HtmlOptions(false);
        options.setPrintCharacterPage(false);
        setOptions.accept(options);
        return new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlLineNrTest.StubContent(lines, Map.of())));
    }

    @Test
    void takeNumbersBeforeTheCharacter() {
        String html = print(options -> options.setPrintTakeNumbers(true));
        assertTrue(html.contains("<p class=\"character\" data-line=\"3\">"
                + "<span class=\"line-number\" style=\"right: calc(100% + 32px)\">0</span>WACHE"), html);
        assertFalse(print(options -> options.setPrintTakeNumbers(false)).contains("line-number\""));
    }

    @Test
    void theChosenCharacterIsHighlighted() {
        String html = print(options -> {
            options.setCustomCharacterScript(true);
            options.setCustomCharacter("könig");
        });
        assertTrue(html.contains("<p class=\"character highlighted\" data-line=\"0\">"), html);
        assertTrue(html.contains("<p class=\"character\" data-line=\"3\">"), html);
        assertFalse(print(options -> options.setCustomCharacter("KÖNIG")).contains("highlighted\" data"),
                "only if highlighting is switched on");
    }

    @Test
    void pageNumbersCanBeSwitchedOff() {
        assertTrue(print(options -> { }).contains("data-page-numbers=\"true\""));
        assertTrue(print(options -> options.setPrintPageNumbers(false)).contains("data-page-numbers=\"false\""));
    }
}
