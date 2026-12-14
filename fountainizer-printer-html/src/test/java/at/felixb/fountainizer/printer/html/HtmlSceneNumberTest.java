package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The number of a scene stands beside its heading on both sides, as in the PDF. */
class HtmlSceneNumberTest {

    record Heading(String text, String number) implements Line {
        @Override public LineType getLineType() { return LineType.HEADING; }
        @Override public HeadingType getHeadingType() { return HeadingType.INT; }
        @Override public int getLineNr() { return 0; }
        @Override public boolean emptyText() { return false; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return text; }
        @Override public Line getPrev() { return null; }
        @Override public Line getNext() { return null; }
        @Override public boolean hasNext() { return false; }
        @Override public boolean hasPrev() { return false; }
        @Override public StylizedText getRichString() { return StubText.plain(text); }
        @Override public Optional<String> getSceneNumber() { return Optional.ofNullable(number); }
    }

    private static String print(Line line) {
        return print(line, java.util.Set.of());
    }

    private static String print(Line line, java.util.Set<LineType> numbered) {
        HtmlOptions options = new HtmlOptions(false);
        options.setNumbered(numbered);
        return new HtmlPrinter(options).printToString(
                new HtmlLineNrTest.StubResult(new HtmlDualDialogueTest.DualContent(List.of(line))));
    }

    @Test
    void theNumberStandsOnBothSides() {
        String html = print(new Heading("INT. HOUSE - DAY", "12A"));
        assertTrue(html.contains("<span class=\"line-number\" style=\"right: calc(100% + 139px)\">12A</span>"
                + "<span class=\"line-number\" style=\"left: calc(100% + 32px)\">12A</span>"), html);
        assertTrue(html.contains("INT. HOUSE - DAY"), html);
    }

    @Test
    void aHeadingWithoutANumberHasNone() {
        assertFalse(print(new Heading("INT. HOUSE - DAY", null)).contains("line-number\""));
    }

    @Test
    void numberedScenesWithoutTheirOwnNumberAreCounted() {
        String html = print(new Heading("INT. HOUSE - DAY", null), java.util.Set.of(LineType.HEADING));
        assertTrue(html.contains("\">1</span>"), html);
    }
}
