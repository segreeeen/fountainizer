package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Numbered paragraphs have their number in the left margin; the name over a dialogue is set apart as chosen. */
class HtmlNumbersAndNamesTest {

    private static String print(Set<LineType> numbered, Set<TextEmphasis> style) {
        List<HtmlDualDialogueTest.DualLine> all = new ArrayList<>();
        Object[] lines = {LineType.ACTION, "Jim sits.", LineType.EMPTY, "", LineType.ACTION, "Ann waits.",
                LineType.EMPTY, "", LineType.CHARACTER, "JIM", LineType.DIALOGUE, "Hello."};
        for (int i = 0; i < lines.length; i += 2) {
            all.add(new HtmlDualDialogueTest.DualLine((LineType) lines[i], false, all.size(), (String) lines[i + 1],
                    all));
        }
        HtmlOptions options = new HtmlOptions(false);
        options.setNumbered(numbered);
        options.setCharacterStyle(style);
        return new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlDualDialogueTest.DualContent(new ArrayList<Line>(all))));
    }

    @Test
    void actionIsNumberedByParagraph() {
        String html = print(Set.of(LineType.ACTION), Set.of());
        assertTrue(html.contains("<span class=\"line-number\" style=\"right: calc(100% + 32px)\">1</span>"), html);
        assertTrue(html.contains(">2</span>"), html);
        assertFalse(html.contains(">0</span>"), html); // no take numbers
        assertFalse(print(Set.of(), Set.of()).contains("line-number\""));
    }

    @Test
    void theNameIsSetApart() {
        String html = print(Set.of(), Set.of(TextEmphasis.BOLD, TextEmphasis.UNDERLINE));
        assertTrue(html.contains("class=\"character name-bold name-underline\""), html);
    }

    @Test
    void theNumbersStandWhereThePageLayoutSays() {
        HtmlOptions options = new HtmlOptions(false);
        options.setNumbered(Set.of(LineType.ACTION));
        options.setPageLayout(options.pageLayout().withNumberPlace(LineType.ACTION,
                new at.felixb.fountainizer.core.api.types.PageLayout.NumberPlace(
                        at.felixb.fountainizer.core.api.types.PageLayout.NumberSide.RIGHT, 36)));
        List<HtmlDualDialogueTest.DualLine> all = new ArrayList<>();
        all.add(new HtmlDualDialogueTest.DualLine(LineType.ACTION, false, 0, "Jim sits.", all));
        String html = new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlDualDialogueTest.DualContent(new ArrayList<Line>(all))));
        assertTrue(html.contains("<span class=\"line-number\" style=\"left: calc(100% + 101px)\">1</span>"), html);
        assertFalse(html.contains("right: calc(100%"), html);
    }
}
