package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** The HTML pages follow the page layout of the options, like the PDF; points of the print are px at 96 dpi. */
class HtmlPageLayoutTest {

    @Test
    void pageOfTheStandardLayout() {
        String css = HtmlPageLayout.css(TestPageLayout.standard());
        // US Letter, margins 60 40 80 80 pt
        assertTrue(css.contains(".page { width: 816.00px; height: 1056.00px; padding: 80.00px 53.33px 106.67px "
                + "106.67px; }"), css);
        assertTrue(css.contains("p.dialogue { margin: 0.00px 106.67px 0.00px 53.33px; text-align: left; }"), css);
        assertTrue(css.contains("p.transition { margin: 0.00px 213.33px 0.00px 0.00px; text-align: right; }"), css);
        assertTrue(css.contains("p.lyrics.in-dialogue { margin: 0.00px 106.67px 0.00px 53.33px; text-align: left; }"),
                css);
    }

    @Test
    void otherPaperAndOwnSpacing() {
        TestPageLayout layout = TestPageLayout.of(TestPageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4)
                .withSpacing(LineType.HEADING, new TestPageLayout.Spacing(0, 0, 12, 6, PageLayout.Alignment.CENTER));
        String css = HtmlPageLayout.css(layout);
        assertTrue(css.contains(".page { width: 793.71px; height: 1122.52px; padding: 96.00px 96.00px 96.00px "
                + "144.00px; }"), css);
        assertTrue(css.contains("p.heading { margin: 16.00px 0.00px 8.00px 0.00px; text-align: center; }"), css);
    }

    @Test
    void theHtmlHasTheLayout() {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setPageLayout(TestPageLayout.of(TestPageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4));
        Content empty = new Content() {
            @Override public Map<String, List<Line>> getCustomTitlePageFields() { return Map.of(); }
            @Override public Map<String, List<Line>> getTitlePageFields() { return Map.of(); }
            @Override public Line get(int i) { return null; }
            @Override public Line getFirst() { return null; }
            @Override public Optional<Line> getNext(Line l) { return Optional.empty(); }
            @Override public Optional<Line> getPrev(Line l) { return Optional.empty(); }
            @Override public int getLineCount() { return 0; }
            @Override public Map<LineType, List<Line>> getTitlepageLines() { return Map.of(); }
            @Override public Iterator<Line> iterator() { return Collections.emptyIterator(); }
        };
        ParserResult result = new ParserResult() {
            @Override public Content content() { return empty; }
            @Override public MetaData metaData() { return null; }
        };
        String html = new HtmlPrinter(options).printToString(result);
        assertTrue(html.contains(".page { width: 793.71px"), html);
    }
}
