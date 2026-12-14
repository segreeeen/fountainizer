package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Take numbers, page numbers and the marked characters, as the PDF prints them. */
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
    void theChosenCharacterIsMarkedInLightRed() {
        String html = print(options -> {
            options.setCustomCharacterScript(true);
            options.setCustomCharacter("könig");
        });
        assertTrue(html.contains("<mark style=\"background-color: #ffcdd2\">KÖNIG (V.O.)</mark>"), html);
        assertFalse(print(options -> options.setCustomCharacter("KÖNIG")).contains("<mark"),
                "only if highlighting is switched on");
    }

    @Test
    void eachMarkedCharacterInItsColour() {
        String html = print(options -> {
            java.util.Map<String, at.felixb.fountainizer.core.api.types.Rgb> colours = new java.util.LinkedHashMap<>();
            colours.put("König", at.felixb.fountainizer.core.api.types.Rgb.of("#fff59d"));
            options.setHighlightedCharacters(colours);
        });
        assertTrue(html.contains("<mark style=\"background-color: #fff59d\">KÖNIG (V.O.)</mark>"), html);
        assertFalse(html.contains("color: #ff0000"), html);
    }

    @Test
    void pageNumbersCanBeSwitchedOff() {
        assertTrue(print(options -> { }).contains("data-page-numbers=\"true\""));
        assertTrue(print(options -> options.setPrintPageNumbers(false)).contains("data-page-numbers=\"false\""));
    }
}
