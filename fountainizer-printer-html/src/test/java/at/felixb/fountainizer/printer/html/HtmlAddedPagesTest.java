package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.printer.page.Alignment;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

import static at.felixb.fountainizer.printer.html.TestPages.added;
import static at.felixb.fountainizer.printer.html.TestPages.block;
import static at.felixb.fountainizer.printer.html.TestPages.cell;
import static at.felixb.fountainizer.printer.html.TestPages.fill;
import static at.felixb.fountainizer.printer.html.TestPages.fit;
import static at.felixb.fountainizer.printer.html.TestPages.page;
import static at.felixb.fountainizer.printer.html.TestPages.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Pages the caller adds, as the PDF prints them: where they go, the columns, wrapping and blocks on pages. */
class HtmlAddedPagesTest {

    /** The pages of the HTML, each with what it holds. */
    private static List<String> pages(String html) {
        List<String> pages = new ArrayList<>();
        Matcher page = Pattern.compile("<div class=\"page[ \"]").matcher(html);
        int start = -1;
        while (page.find()) {
            if (start >= 0) {
                pages.add(html.substring(start, page.start()));
            }
            start = page.start();
        }
        if (start >= 0) {
            pages.add(html.substring(start));
        }
        return pages;
    }

    private static String print(List<TestPages.TestAdded> added) {
        List<HtmlDualDialogueTest.DualLine> all = new ArrayList<>();
        all.add(new HtmlDualDialogueTest.DualLine(LineType.ACTION, false, 0, "The script.", all));
        TestOptions options = new TestOptions();
        options.setPrintPageNumbers(false);
        String html = new HtmlPrinter(options, added).printToString(
                new HtmlLineNrTest.StubResult(new HtmlDualDialogueTest.DualContent(new ArrayList<Line>(all))));
        return html.substring(html.indexOf("<body"));
    }

    private static List<String> print(TestPages.TestPage page) {
        return pages(print(List.of(added(Place.AFTER_TITLE_PAGE, page))));
    }

    @Test
    void addedPagesGoWhereTheirPlaceSaysInTheOrderGiven() {
        List<String> pages = pages(print(List.of(
                added(Place.AFTER_SCRIPT, page(List.of(fill()), block(0, row(cell("Last", 0))))),
                added(Place.AFTER_TITLE_PAGE, page(List.of(fill()), block(0, row(cell("First", 0))))),
                added(Place.AFTER_TITLE_PAGE, page(List.of(fill()), block(0, row(cell("Second", 0))))))));
        assertEquals(4, pages.size(), String.join("\n", pages));
        assertTrue(pages.get(0).contains(">First<"));
        assertTrue(pages.get(1).contains(">Second<"), "each page content starts on a page of its own");
        assertTrue(pages.get(2).contains("The script."));
        assertTrue(pages.get(3).contains(">Last<"));
    }

    @Test
    void aFittingColumnIsAsWideAsItsWidestTextAndAFillingOneTakesTheRest() {
        String page = print(page(List.of(fit(), fill(), fit()),
                block(0, row(cell("Name:", 0), cell("Jim", 1), new TestPages.TestCell("12 Takes", 2, 1,
                        Alignment.RIGHT, Set.of(TextEmphasis.BOLD)))),
                block(0, row(cell("Traits:", 0), cell("charming", 1))))).getFirst();
        assertTrue(page.contains("--added-columns: 7ch minmax(0, 1fr) 8ch;"), page);
        assertTrue(page.contains("<span class=\"added-cell\" style=\"grid-column: 3 / span 1; text-align: right;\">"
                + "<strong>12 Takes</strong></span>"), page);
    }

    @Test
    void aLongTextWrapsInItsColumnAndANewLineStartsALine() {
        String words = String.join(" ", IntStream.range(0, 30).mapToObj(i -> "word" + i).toList());
        String page = print(page(List.of(fit(), fill()),
                block(0, row(cell("Label", 0), cell(words + "\nnext", 1)), row(cell("After", 0))))).getFirst();
        // the text column of the standard layout is 492 pt wide; the filling column is what "Label" and the gap leave
        int width = HtmlPages.charactersIn(492 * HtmlPages.PX_PER_POINT) - "Label".length() - HtmlAddedPages.GAP;
        List<String> lines = HtmlAddedPages.wrap(words + "\nnext", width);
        assertTrue(lines.size() > 2 && lines.getLast().equals("next"), lines.toString());
        assertTrue(lines.stream().allMatch(line -> line.length() <= width), lines.toString());
        int at = -1;
        for (String line : lines) {
            int found = page.indexOf(">" + line + "</span>", at + 1);
            assertTrue(found > at, "each line a row of its own, in order: " + line + " in " + page);
            at = found;
        }
        assertTrue(page.indexOf(">After<") > at, "the next row below the longest cell");
    }

    @Test
    void aBlockThatDoesNotFitStartsOnTheNextPageWithoutTheSpaceBeforeIt() {
        List<TestPages.TestBlock> blocks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            blocks.add(block(1, row(cell("line " + i, 0)), row(cell("more " + i, 0))));
        }
        List<String> pages = print(new TestPages.TestPage(List.of(fill()), blocks));
        assertTrue(pages.get(0).contains("margin-top: 1.3em;\"><div class=\"added-line\">"
                + "<span class=\"added-cell\" style=\"grid-column: 1 / span 1; text-align: left;\">line 1<"),
                "an empty line before a block");
        String second = pages.get(1);
        Matcher first = Pattern.compile(">(line|more) (\\d+)<").matcher(second);
        assertTrue(first.find());
        assertEquals("line", first.group(1), "a block is not split");
        assertTrue(pages.get(0).contains(">more " + (Integer.parseInt(first.group(2)) - 1) + "<"));
        assertTrue(second.startsWith("<div class=\"page addedpage\"><div class=\"added\">"
                + "<div class=\"added-block\" style=\"--added-columns: minmax(0, 1fr);\">"),
                "no empty line at the top of a page: " + second);
    }

    @Test
    void aBlockLongerThanAPageStartsOnANewPageAndRunsOn() {
        List<TestPages.TestRow> rows = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            rows.add(row(cell("row " + i, 0)));
        }
        List<String> pages = print(page(List.of(fill()), block(0, row(cell("before", 0))),
                new TestPages.TestBlock(1, rows)));
        assertTrue(pages.get(0).contains(">before<") && !pages.get(0).contains(">row 0<"), pages.get(0));
        assertTrue(pages.get(1).contains(">row 0<"), "like any block that does not fit, it starts on the next page");
        assertTrue(pages.get(2).contains(">row 99<") || pages.get(3).contains(">row 99<"), "and runs on");
    }

    @Test
    void aCellOutsideTheColumnsIsRefused() {
        TestPages.TestPage page = page(List.of(fill()), block(0, row(cell("x", 1))));
        assertThrows(IllegalArgumentException.class, () -> print(page));
    }
}
