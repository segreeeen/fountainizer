package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every printed line carries its line in the original text, so an editor can find the element of a source line. */
class HtmlLineNrTest {

    record StubLine(LineType type, int lineNr, String text, List<StubLine> all) implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public int getSectionLevel() { return 0; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        @Override public LineType getLineType() { return type; }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return lineNr; }
        @Override public boolean emptyText() { return type == LineType.EMPTY; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return text; }
        @Override public Line getPrev() { return hasPrev() ? all.get(all.indexOf(this) - 1) : null; }
        @Override public Line getNext() { return hasNext() ? all.get(all.indexOf(this) + 1) : null; }
        @Override public boolean hasNext() { return all.indexOf(this) < all.size() - 1; }
        @Override public boolean hasPrev() { return all.indexOf(this) > 0; }
        @Override public StylizedText getRichString() { return StubText.plain(text); }
        @Override public Optional<String> getNumber() {
            return type == LineType.CHARACTER ? Optional.of("0") : Optional.empty();
        }
    }

    record StubContent(List<StubLine> lines, Map<LineType, List<Line>> titlePage) implements Content {
        @Override public Map<String, List<Line>> getCustomTitlePageFields() { return Map.of(); }
        @Override public Map<String, List<Line>> getTitlePageFields() { return Map.of(); }
        @Override public Line get(int i) { return i < lines.size() ? lines.get(i) : null; }
        @Override public Line getFirst() { return lines.isEmpty() ? null : lines.get(0); }
        @Override public Optional<Line> getNext(Line l) { return Optional.ofNullable(l.getNext()); }
        @Override public Optional<Line> getPrev(Line l) { return Optional.ofNullable(l.getPrev()); }
        @Override public int getLineCount() { return lines.size(); }
        @Override public Map<LineType, List<Line>> getTitlepageLines() { return titlePage; }
        @Override public Iterator<Line> iterator() { return new ArrayList<Line>(lines).iterator(); }
    }

    record StubResult(Content content) implements ParserResult {
        @Override public MetaData metaData() { return null; }
    }

    private static String print(Content content) {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(true);
        options.setPrintTakeNumbers(false); // only the line numbers here; take numbers in HtmlOptionsTest
        HtmlPrinter printer = new HtmlPrinter(options);
        return printer.printToString(new StubResult(content));
    }

    @Test
    void scriptLinesCarryTheirLineNr() {
        List<StubLine> lines = new ArrayList<>();
        lines.add(new StubLine(LineType.HEADING, 3, "INT. HOUSE - DAY", lines));
        lines.add(new StubLine(LineType.EMPTY, 4, "", lines));
        lines.add(new StubLine(LineType.CHARACTER, 5, "ALICE", lines));
        lines.add(new StubLine(LineType.DIALOGUE, 6, "Hello.", lines));
        lines.add(new StubLine(LineType.LYRICS, 7, "La la la", lines));

        String html = print(new StubContent(lines, Map.of()));

        assertTrue(html.contains("<p class=\"heading\" data-line=\"3\">INT. HOUSE - DAY</p>"), html);
        assertTrue(html.contains("<p class=\"character\" data-line=\"5\">ALICE</p>"), html);
        assertTrue(html.contains("<p class=\"dialogue\" data-line=\"6\">Hello.</p>"), html);
        assertTrue(html.contains("<p class=\"lyrics in-dialogue\" data-line=\"7\">La la la</p>"), html);
        assertFalse(html.contains("data-line=\"4\""), "empty lines are not printed as elements: " + html);
    }

    @Test
    void centeredLinesArePrinted() {
        List<StubLine> lines = new ArrayList<>();
        lines.add(new StubLine(LineType.CENTERED, 4, "THE END", lines));

        String html = print(new StubContent(lines, Map.of()));

        assertTrue(html.contains("<p class=\"centered\" data-line=\"4\">THE END</p>"), html);
    }

    @Test
    void pageBreakIsPrintedAsMarker() {
        List<StubLine> lines = new ArrayList<>();
        lines.add(new StubLine(LineType.ACTION, 0, "First page.", lines));
        lines.add(new StubLine(LineType.PAGEBREAK, 1, "===", lines));
        lines.add(new StubLine(LineType.ACTION, 2, "Second page.", lines));

        String html = print(new StubContent(lines, Map.of()));

        // the marker ends its page; what follows is on the next one
        assertTrue(html.contains("<p class=\"action\" data-line=\"0\">First page.</p>"
                + "<div class=\"pagebreak\" data-line=\"1\"></div><div class=\"page-number\">1</div></div>"
                + "<div class=\"page\"><p class=\"action\" data-line=\"2\">Second page.</p>"), html);
    }

    @Test
    void titlePageLinesCarryTheirLineNr() {
        List<StubLine> titleLines = new ArrayList<>();
        titleLines.add(new StubLine(LineType.TITLEPAGE_TITLE, 0, "Big Fish", titleLines));
        titleLines.add(new StubLine(LineType.TITLEPAGE_CENTERED, 1, "John August", titleLines));

        String html = print(new StubContent(List.of(), Map.of(
                LineType.TITLEPAGE_TITLE, List.of(titleLines.get(0)),
                LineType.TITLEPAGE_CENTERED, List.of(titleLines.get(1)))));

        assertTrue(html.contains("<p class=\"titlepage_title\" data-line=\"0\">Big Fish</p>"), html);
        assertTrue(html.contains("<p class=\"titlepage_center\" data-line=\"1\">John August</p>"), html);
    }

    @Test
    void theTitlePageHasTheTitleBlockAndTheContactAtTheBottomLeftTheDateAtTheBottomRight() {
        List<StubLine> titleLines = new ArrayList<>();
        titleLines.add(new StubLine(LineType.TITLEPAGE_TITLE, 0, "Big Fish", titleLines));
        titleLines.add(new StubLine(LineType.TITLEPAGE_RIGHT, 1, "1/20/2003", titleLines));
        titleLines.add(new StubLine(LineType.TITLEPAGE_LEFT, 2, "john@example.com", titleLines));

        String html = print(new StubContent(List.of(), Map.of(
                LineType.TITLEPAGE_TITLE, List.of(titleLines.get(0)),
                LineType.TITLEPAGE_RIGHT, List.of(titleLines.get(1)),
                LineType.TITLEPAGE_LEFT, List.of(titleLines.get(2)))));

        assertTrue(html.contains("<div class=\"titlepage_main\"><div class=\"titlepage_entry\">"
                + "<p class=\"titlepage_title\" data-line=\"0\">Big Fish</p></div></div>"), html);
        assertTrue(html.contains("<div class=\"titlepage_bottom_left\"><div class=\"titlepage_entry\">"
                + "<p class=\"titlepage_left\" data-line=\"2\">john@example.com</p></div></div>"), html);
        assertTrue(html.contains("<div class=\"titlepage_bottom_right\"><div class=\"titlepage_entry\">"
                + "<p class=\"titlepage_right\" data-line=\"1\">1/20/2003</p></div></div>"), html);
    }
}
