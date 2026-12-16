package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The title page is printed when set in the options and added pages when there are any, as in the PDF, but never as
 * empty pages.
 */
class HtmlPagesTest {

    private record StubLine(LineType type, int lineNr, String text) implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public int getSectionLevel() { return 0; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        @Override public LineType getLineType() { return type; }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return lineNr; }
        @Override public boolean emptyText() { return false; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return text; }
        @Override public Line getPrev() { return null; }
        @Override public Line getNext() { return null; }
        @Override public boolean hasNext() { return false; }
        @Override public boolean hasPrev() { return false; }
        @Override public StylizedText getRichString() { return StubText.plain(text); }
        @Override public Optional<String> getNumber() { return Optional.empty(); }
    }

    private record StubContent(Map<LineType, List<Line>> titlePage) implements Content {
        @Override public Map<String, List<Line>> getCustomTitlePageFields() { return Map.of(); }
        @Override public Map<String, List<Line>> getTitlePageFields() { return Map.of(); }
        @Override public Line get(int i) { return null; }
        @Override public Line getFirst() { return null; }
        @Override public Optional<Line> getNext(Line l) { return Optional.empty(); }
        @Override public Optional<Line> getPrev(Line l) { return Optional.empty(); }
        @Override public int getLineCount() { return 0; }
        @Override public Map<LineType, List<Line>> getTitlepageLines() { return titlePage; }
        @Override public Iterator<Line> iterator() { return Collections.emptyIterator(); }
    }

    private record StubResult(Content content, MetaData metaData) implements ParserResult {
    }

    private static final Line TITLE = new StubLine(LineType.TITLEPAGE_TITLE, 0, "Big Fish");

    private static final ParserResult SCRIPT = new StubResult(
            new StubContent(Map.of(LineType.TITLEPAGE_TITLE, List.of(TITLE))), null);

    private static String print(boolean titlePage, List<TestPages.TestAdded> added) {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(titlePage);
        return new HtmlPrinter(options, added).printToString(SCRIPT);
    }

    @Test
    void titlePageThenAddedPage() {
        String html = print(true, TestPages.onePage());
        int title = html.indexOf("Big Fish");
        int added = html.indexOf("class=\"page addedpage\"");
        assertTrue(title >= 0 && added > title, "title page before the added page: " + html);
        assertTrue(html.indexOf("Characters") > added, html);
    }

    @Test
    void pagesCanBeSwitchedOff() {
        String html = print(false, List.of());
        assertFalse(html.contains("Big Fish"), html);
        assertFalse(html.contains("class=\"titlepage\""), html);
        assertFalse(html.contains("class=\"page addedpage\""), html);
    }

    @Test
    void noTitlePageWithoutTitlePageLines() {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(true);
        String html = new HtmlPrinter(options).printToString(new StubResult(new StubContent(Map.of()), null));
        assertFalse(html.contains("class=\"titlepage\""), html);
    }

    @Test
    void noAddedPageWithoutContent() {
        String html = print(true, List.of(TestPages.added(Place.AFTER_TITLE_PAGE)));
        assertFalse(html.contains("class=\"page addedpage\""), html);
    }
}
