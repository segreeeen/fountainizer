package at.felixb.fountainizer.printer.html;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static j2html.TagCreator.p;
import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * The pages are set in Java: lines wrapped by words, dialogues kept together, blocks higher than a page split, page
 * breaks.
 */
class HtmlPaginationTest {

    @Test
    void wrapsBetweenWords() {
        assertEquals(List.of(), HtmlPages.wrap("one two", 7));
        assertEquals(List.of(4), HtmlPages.wrap("one two", 6));
        assertEquals(List.of(4, 8), HtmlPages.wrap("one two six", 4), "spaces stay at the end of a line");
    }

    @Test
    void cutsWordsLongerThanALine() {
        assertEquals(List.of(3, 6), HtmlPages.wrap("abcdefgh", 3));
        assertEquals(List.of(2, 5), HtmlPages.wrap("a bcdefg", 3));
    }

    @Test
    void charactersInAWidth() {
        assertEquals(60, HtmlPages.charactersIn(60 * HtmlPages.CHARACTER_WIDTH));
        assertEquals(59, HtmlPages.charactersIn(60 * HtmlPages.CHARACTER_WIDTH - 0.5));
    }

    private static HtmlPages.Element line(String text, HtmlPages.Role role) {
        return new HtmlPages.Element(p(text), role, HtmlPages.LINE_HEIGHT, 0, 0);
    }

    @Test
    void aBlockThatDoesNotFitStartsTheNextPage() {
        List<HtmlPages.Element> elements = new ArrayList<>();
        elements.add(line("a", HtmlPages.Role.SINGLE));
        elements.add(line("b", HtmlPages.Role.SINGLE));
        elements.add(line("ALICE", HtmlPages.Role.DIALOGUE_START));
        elements.add(line("Hello.", HtmlPages.Role.IN_DIALOGUE));

        List<List<j2html.tags.DomContent>> pages = HtmlPages.fill(elements, 3.5 * HtmlPages.LINE_HEIGHT);

        assertEquals(2, pages.size());
        assertEquals(2, pages.get(0).size());
        assertEquals(2, pages.get(1).size(), "the dialogue stays together");
    }

    /** A paragraph of {@code lines} lines that can be split; every part shows which lines it has. */
    private static HtmlPages.Element paragraph(String name, int lines, HtmlPages.Role role) {
        HtmlPages.Part part = (from, to) -> p(name + " " + from + "-" + to);
        return new HtmlPages.Element(part.lines(0, lines), role, lines * HtmlPages.LINE_HEIGHT, 0, 0, part);
    }

    private static List<String> texts(List<j2html.tags.DomContent> page) {
        return page.stream().map(j2html.tags.DomContent::render).map(html -> html.replaceAll("<[^>]+>", "")).toList();
    }

    @Test
    void aDialogueHigherThanAPageStartsWhereItIsAndGoesOnOnTheNextPage() {
        List<HtmlPages.Element> elements = new ArrayList<>();
        elements.add(line("a", HtmlPages.Role.SINGLE));
        elements.add(line("ALICE", HtmlPages.Role.DIALOGUE_START));
        for (int i = 1; i <= 5; i++) {
            elements.add(line("line " + i, HtmlPages.Role.IN_DIALOGUE));
        }
        elements.add(line("b", HtmlPages.Role.SINGLE));

        List<List<j2html.tags.DomContent>> pages = HtmlPages.fill(elements, 3 * HtmlPages.LINE_HEIGHT);

        assertEquals(List.of(List.of("a", "ALICE", "line 1"), List.of("line 2", "line 3", "line 4"),
                List.of("line 5", "b")), pages.stream().map(HtmlPaginationTest::texts).toList());
    }

    @Test
    void aParagraphHigherThanAPageIsSplitBetweenItsLines() {
        List<HtmlPages.Element> elements = new ArrayList<>();
        elements.add(line("a", HtmlPages.Role.SINGLE));
        elements.add(line("ALICE", HtmlPages.Role.DIALOGUE_START));
        elements.add(paragraph("speech", 9, HtmlPages.Role.IN_DIALOGUE));
        elements.add(line("b", HtmlPages.Role.SINGLE));

        List<List<j2html.tags.DomContent>> pages = HtmlPages.fill(elements, 4 * HtmlPages.LINE_HEIGHT);

        assertEquals(List.of(List.of("a", "ALICE", "speech 0-2"), List.of("speech 2-6"),
                List.of("speech 6-9", "b")), pages.stream().map(HtmlPaginationTest::texts).toList());
    }

    @Test
    void aParagraphThatFitsOnAPageIsNotSplit() {
        List<HtmlPages.Element> elements = List.of(
                line("a", HtmlPages.Role.SINGLE),
                line("b", HtmlPages.Role.SINGLE),
                paragraph("action", 3, HtmlPages.Role.SINGLE));

        List<List<j2html.tags.DomContent>> pages = HtmlPages.fill(elements, 4 * HtmlPages.LINE_HEIGHT);

        assertEquals(List.of(List.of("a", "b"), List.of("action 0-3")),
                pages.stream().map(HtmlPaginationTest::texts).toList());
    }

    @Test
    void marginsOfNeighboursCollapse() {
        double line = HtmlPages.LINE_HEIGHT;
        List<HtmlPages.Element> elements = List.of(
                new HtmlPages.Element(p("a"), HtmlPages.Role.SINGLE, line, 0, 10),
                new HtmlPages.Element(p("b"), HtmlPages.Role.SINGLE, line, 10, 0));

        assertEquals(1, HtmlPages.fill(elements, 2 * line + 10).size(), "one margin of 10 px between them");
        assertEquals(2, HtmlPages.fill(elements, 2 * line + 9).size());
    }

    @Test
    void aPageBreakEndsItsPage() {
        List<HtmlPages.Element> elements = List.of(
                line("a", HtmlPages.Role.SINGLE),
                new HtmlPages.Element(p(), HtmlPages.Role.PAGE_BREAK, 0, 0, 0),
                line("b", HtmlPages.Role.SINGLE));

        List<List<j2html.tags.DomContent>> pages = HtmlPages.fill(elements, 100 * HtmlPages.LINE_HEIGHT);

        assertEquals(2, pages.size());
        assertEquals(2, pages.get(0).size(), "the marker stays at the end of its page");
    }
}
