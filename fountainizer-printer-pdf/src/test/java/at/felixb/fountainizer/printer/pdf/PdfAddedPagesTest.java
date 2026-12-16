package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.printer.page.Alignment;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.IntStream;

import static at.felixb.fountainizer.printer.pdf.TestPages.added;
import static at.felixb.fountainizer.printer.pdf.TestPages.block;
import static at.felixb.fountainizer.printer.pdf.TestPages.cell;
import static at.felixb.fountainizer.printer.pdf.TestPages.fill;
import static at.felixb.fountainizer.printer.pdf.TestPages.fit;
import static at.felixb.fountainizer.printer.pdf.TestPages.page;
import static at.felixb.fountainizer.printer.pdf.TestPages.row;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Pages the caller adds: where they go in the print, how wide the columns are, how texts wrap and how blocks are put
 * on pages. The standard test layout is Letter with margins of 60 (top), 40 (right), 80 (bottom) and 80 (left), so the
 * text column is 492 pt wide; a character of Courier Prime, 12 pt, is 7.2 pt wide.
 */
class PdfAddedPagesTest {

    private static final float LEFT = 80;
    private static final float RIGHT = 612 - 40;
    private static final float CHARACTER = PdfLayout.CHARACTER_WIDTH;

    /** A line of text on a page: its text and where its first letter stands, from the top of the page. */
    private record Run(int page, String text, float x, float y) {
    }

    private static List<Run> print(String script, boolean titlePage, List<TestPages.TestAdded> added)
            throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(titlePage);
        options.setPrintPageNumbers(false);
        ParserResult parsed = FountainParserFactory.create(options).parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options, added)
                .printToBytes(parsed))) {
            List<Run> runs = new ArrayList<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    // the stripper joins what stands on one line: split where letters are far apart
                    StringBuilder part = new StringBuilder();
                    TextPosition first = null;
                    TextPosition previous = null;
                    for (TextPosition position : positions) {
                        if (previous != null && position.getXDirAdj() - previous.getXDirAdj() > 2 * CHARACTER) {
                            add(first, part);
                            part.setLength(0);
                            first = null;
                        }
                        if (first == null) {
                            first = position;
                        }
                        part.append(position.getUnicode());
                        previous = position;
                    }
                    add(first, part);
                }

                private void add(TextPosition first, StringBuilder part) {
                    if (first != null && !part.toString().isBlank()) {
                        runs.add(new Run(getCurrentPageNo(), part.toString().strip(), first.getXDirAdj(),
                                first.getYDirAdj()));
                    }
                }
            };
            stripper.getText(pdf);
            return runs;
        }
    }

    private static List<Run> print(TestPages.TestPage page) throws IOException {
        return print("INT. HOUSE - DAY\n", false, List.of(added(Place.AFTER_TITLE_PAGE, page)));
    }

    private static Run find(List<Run> runs, String text) {
        return runs.stream().filter(run -> run.text().equals(text)).findFirst()
                .orElseThrow(() -> new AssertionError("Not printed: " + text + " in " + runs));
    }

    private static float lineHeight(List<Run> runs, String first, String second) {
        return find(runs, second).y() - find(runs, first).y();
    }

    @Test
    void addedPagesGoWhereTheirPlaceSaysInTheOrderGiven() throws IOException {
        List<TestPages.TestAdded> added = List.of(
                added(Place.AFTER_SCRIPT, page(List.of(fill()), block(0, row(cell("Last", 0))))),
                added(Place.AFTER_TITLE_PAGE, page(List.of(fill()), block(0, row(cell("First", 0))))),
                added(Place.AFTER_TITLE_PAGE, page(List.of(fill()), block(0, row(cell("Second", 0))))));
        List<Run> runs = print("Title: Big Fish\n\nINT. HOUSE - DAY\n", true, added);
        assertEquals(1, find(runs, "BIG FISH").page());
        assertEquals(2, find(runs, "First").page());
        assertEquals(3, find(runs, "Second").page(), "each page content starts on a page of its own");
        assertEquals(4, find(runs, "INT. HOUSE - DAY").page());
        assertEquals(5, find(runs, "Last").page());
    }

    @Test
    void aFittingColumnIsAsWideAsItsWidestTextAndTwoColumnsAreTwoCharactersApart() throws IOException {
        List<Run> runs = print(page(List.of(fit(), fill(), fit()),
                block(0, row(cell("Name:", 0), cell("Jim", 1), new TestPages.TestCell("12 Takes", 2, 1,
                        Alignment.RIGHT, Set.of()))),
                block(0, row(cell("Traits:", 0), cell("charming", 1)))));
        assertEquals(LEFT, find(runs, "Name:").x(), 0.1);
        assertEquals(LEFT + ("Traits:".length() + 2) * CHARACTER, find(runs, "Jim").x(), 0.1);
        assertEquals(LEFT + ("Traits:".length() + 2) * CHARACTER, find(runs, "charming").x(), 0.1);
        assertEquals(RIGHT - "12 Takes".length() * CHARACTER, find(runs, "12 Takes").x(), 0.1, "flush right");
    }

    @Test
    void aCellAcrossColumnsTakesTheirWidthAndTheSpaceBetween() throws IOException {
        List<Run> runs = print(page(List.of(fit(), fill()),
                block(0, row(new TestPages.TestCell("HEADING", 0, 2, Alignment.CENTER, Set.of(TextEmphasis.BOLD)))),
                block(0, row(cell("Label", 0), cell("text", 1)))));
        assertEquals(LEFT + (RIGHT - LEFT - "HEADING".length() * CHARACTER) / 2, find(runs, "HEADING").x(), 0.1);
    }

    @Test
    void aLongTextWrapsInItsColumnAndANewLineStartsALine() throws IOException {
        String words = String.join(" ", IntStream.range(0, 30).mapToObj(i -> "word" + i).toList());
        List<Run> runs = print(page(List.of(fit(), fill()),
                block(0, row(cell("Label", 0), cell(words + "\nnext", 1)), row(cell("After", 0)))));
        float column = LEFT + ("Label".length() + 2) * CHARACTER;
        Run first = runs.stream().filter(run -> run.text().startsWith("word0 ")).findFirst().orElseThrow();
        Run second = runs.stream().filter(run -> run.y() > first.y() && run.text().startsWith("word"))
                .findFirst().orElseThrow();
        assertEquals(column, second.x(), 0.1, "wrapped under the start of its column");
        assertTrue(first.text().length() * CHARACTER <= RIGHT - column, "within the column: " + first.text());
        Run next = find(runs, "next");
        assertEquals(column, next.x(), 0.1);
        assertTrue(next.y() > second.y());
        assertTrue(find(runs, "After").y() > next.y(), "the next row starts below the longest cell");
    }

    @Test
    void aBlockThatDoesNotFitStartsOnTheNextPageWithoutTheSpaceBeforeIt() throws IOException {
        List<TestPages.TestBlock> blocks = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            blocks.add(block(1, row(cell("line " + i, 0)), row(cell("more " + i, 0))));
        }
        List<Run> runs = print(new TestPages.TestPage(List.of(fill()), blocks));
        float lineHeight = lineHeight(runs, "line 0", "more 0");
        assertEquals(3 * lineHeight, find(runs, "line 1").y() - find(runs, "line 0").y(), 0.1,
                "an empty line before a block");
        Run firstOnNextPage = runs.stream().filter(run -> run.page() == 2).findFirst().orElseThrow();
        assertTrue(firstOnNextPage.text().startsWith("line "), "a block is not split: " + firstOnNextPage);
        assertEquals(find(runs, "line 0").y(), firstOnNextPage.y(), 0.1, "no empty line at the top of a page");
    }

    @Test
    void aBlockLongerThanAPageStartsOnANewPageAndRunsOn() throws IOException {
        List<TestPages.TestRow> rows = new ArrayList<>();
        for (int i = 0; i < 100; i++) {
            rows.add(row(cell("row " + i, 0)));
        }
        List<Run> runs = print(page(List.of(fill()), block(0, row(cell("before", 0))),
                new TestPages.TestBlock(1, rows)));
        Run first = find(runs, "row 0");
        assertEquals(2, first.page(), "like any block that does not fit, it starts on the next page");
        assertEquals(find(runs, "before").y(), first.y(), 0.1, "at its top, without the empty line");
        assertTrue(find(runs, "row 99").page() > 2, "and runs on");
        long onSecond = runs.stream().filter(run -> run.page() == 2).count();
        Run firstOnThird = runs.stream().filter(run -> run.page() == 3).findFirst().orElseThrow();
        assertEquals("row " + onSecond, firstOnThird.text(), "broken between two lines");
        assertEquals(first.y(), firstOnThird.y(), 0.1);
    }

    @Test
    void aCellOutsideTheColumnsIsRefused() {
        TestPages.TestPage page = page(List.of(fill()), block(0, row(cell("x", 1))));
        assertThrows(IllegalArgumentException.class, () -> print(page));
    }
}
