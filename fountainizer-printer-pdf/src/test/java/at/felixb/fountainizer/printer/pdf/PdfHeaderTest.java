package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The header of the pages of the script: the name at the left, the page number at the right, in the top margin; not
 * on the title page and the character page, and with it no page number at the bottom.
 */
class PdfHeaderTest {

    private static final String TITLED = """
            Title: **The** Big
                Night
            Author: Someone

            INT. HOUSE - DAY

            Jim sits.

            JIM
            Hello.
            """;

    private static final TestPageLayout.HeaderFooter ON = TestPageLayout.HeaderFooter.NONE.withPrinted(true);

    private Locale locale;

    /** A run of text on a page: its text and where its first letter stands, from the top of the page. */
    private record Run(int page, String text, float x, float y) {
    }

    @BeforeEach
    void english() {
        locale = Locale.getDefault();
        Locale.setDefault(Locale.ENGLISH);
    }

    @AfterEach
    void restore() {
        Locale.setDefault(locale);
    }

    private static List<Run> print(String script, TestPageLayout.HeaderFooter header, boolean pageNumbers,
            String scriptName)
            throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(true);
        options.setPrintCharacterPage(true);
        options.setPrintTakeNumbers(false);
        options.setPrintPageNumbers(pageNumbers);
        options.setScriptName(scriptName);
        options.setPageLayout(TestPageLayout.standard().withHeaderFooter(header));
        ParserResult parsed = FountainParserFactory.create(options).parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            List<Run> runs = new ArrayList<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    // the stripper joins what stands on one line: split where letters are far apart or go back
                    StringBuilder part = new StringBuilder();
                    TextPosition first = null;
                    TextPosition previous = null;
                    for (TextPosition position : positions) {
                        if (previous != null && (position.getXDirAdj() < previous.getXDirAdj()
                                || position.getXDirAdj() - previous.getXDirAdj() > 2 * PdfLayout.CHARACTER_WIDTH)) {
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

    private static List<Run> onPage(List<Run> runs, int page) {
        return runs.stream().filter(run -> run.page() == page).toList();
    }

    private static Run find(List<Run> runs, String text) {
        return runs.stream().filter(run -> run.text().equals(text)).findFirst()
                .orElseThrow(() -> new AssertionError("Not printed: " + text + " in " + runs));
    }

    @Test
    void theHeaderHoldsTheTitleAndThePageNumberAboveTheText() throws IOException {
        List<Run> runs = print(TITLED, ON, true, "file");
        // title page, character page, script
        List<Run> script = onPage(runs, 3);
        Run name = find(script, "The Big Night");
        Run number = find(script, "Page 1");
        Run heading = find(script, "INT. HOUSE - DAY");
        TestPageLayout layout = TestPageLayout.standard();
        assertEquals(layout.margins().left() + PdfHeaderFooter.PADDING, name.x(), 0.01);
        assertEquals(name.y(), number.y(), 0.01);
        assertTrue(name.y() < layout.margins().top(), "in the top margin");
        assertTrue(name.y() > layout.margins().top() - PdfHeaderFooter.space(ON), "not above the bar");
        assertTrue(name.y() < heading.y());
        float columnEnd = layout.paperWidth() - layout.margins().right();
        assertEquals(columnEnd - PdfHeaderFooter.PADDING, number.x() + "Page 1".length() * PdfLayout.CHARACTER_WIDTH,
                0.01);
        assertTrue(script.stream().noneMatch(run -> run.text().equals("1")), "no number at the bottom");
    }

    @Test
    void titleAndCharacterPagesHaveNoHeader() throws IOException {
        List<Run> runs = print(TITLED, ON, true, "file");
        for (int page = 1; page <= 2; page++) {
            assertTrue(onPage(runs, page).stream().noneMatch(run -> run.text().startsWith("Page")
                    || run.text().equals("The Big Night")), "page " + page);
        }
    }

    @Test
    void withoutATitleTheNameOfTheFile() throws IOException {
        List<Run> runs = print("INT. HOUSE - DAY\n\nJim sits.\n", ON, true, "My Script");
        find(runs, "My Script");
        find(runs, "Page 1");
    }

    @Test
    void withoutPageNumbersOnlyTheName() throws IOException {
        List<Run> runs = print(TITLED, ON, false, null);
        List<Run> script = onPage(runs, 3);
        find(script, "The Big Night");
        assertTrue(script.stream().noneMatch(run -> run.text().startsWith("Page") || run.text().equals("1")));
    }

    @Test
    void aLongNameIsCut() throws IOException {
        String longName = "A".repeat(200);
        List<Run> runs = print("INT. HOUSE - DAY\n", ON, true, longName);
        Run name = runs.stream().filter(run -> run.text().startsWith("AAAA")).findFirst().orElseThrow();
        assertTrue(name.text().endsWith("…"), name.text());
        assertTrue(name.text().length() < longName.length());
        find(runs, "Page 1");
    }

    @Test
    void germanSaysSeite() throws IOException {
        Locale.setDefault(Locale.GERMAN);
        find(print("INT. HOUSE - DAY\n", ON, true, null), "Seite 1");
    }

    @Test
    void withoutTheHeaderTheNumberStaysAtTheBottom() throws IOException {
        List<Run> runs = print(TITLED, TestPageLayout.HeaderFooter.NONE, true, "file");
        List<Run> script = onPage(runs, 3);
        assertFalse(script.stream().anyMatch(run -> run.text().equals("The Big Night") || run.text().startsWith("Page")));
        Run number = find(script, "1");
        assertTrue(number.y() > find(script, "Hello.").y(), "below the text");
    }

    @Test
    void lineAndBackgroundDoNotBreakThePrint() throws IOException {
        TestPageLayout.HeaderFooter coloured = new TestPageLayout.HeaderFooter(true, 2, 0, new TestRgb(0xee, 0xdd,
                0xcc),
                TestPageLayout.HeaderFooter.NONE.fields());
        find(print(TITLED, coloured, true, null), "The Big Night");
    }

    @Test
    void headerAndFooterWithEntriesOfTheTitlePage() throws IOException {
        String script = """
                Title: The Big Night
                Author: Ann
                Draft date: 1.2.2026
                Revision: Blue

                INT. HOUSE - DAY

                Jim sits.
                """;
        TestPageLayout.HeaderFooter header = ON.withFields(Map.of(
                PageLayout.HeaderFooter.Place.HEADER_LEFT, PageLayout.HeaderFooter.Field.TITLE,
                PageLayout.HeaderFooter.Place.HEADER_CENTER, PageLayout.HeaderFooter.Field.PAGE_NUMBER,
                PageLayout.HeaderFooter.Place.HEADER_RIGHT, PageLayout.HeaderFooter.Field.REVISION,
                PageLayout.HeaderFooter.Place.FOOTER_LEFT, PageLayout.HeaderFooter.Field.AUTHOR,
                PageLayout.HeaderFooter.Place.FOOTER_RIGHT, PageLayout.HeaderFooter.Field.DRAFT_DATE));
        List<Run> scriptPage = onPage(print(script, header, true, "file"), 2);
        Run title = find(scriptPage, "The Big Night");
        Run page = find(scriptPage, "Page 1");
        Run revision = find(scriptPage, "Blue");
        Run author = find(scriptPage, "Ann");
        Run date = find(scriptPage, "1.2.2026");
        TestPageLayout layout = TestPageLayout.standard();
        float middle = layout.margins().left() + layout.columnWidth() / 2;
        assertEquals(middle, page.x() + "Page 1".length() * PdfLayout.CHARACTER_WIDTH / 2, 0.01, "centered");
        assertEquals(title.y(), revision.y(), 0.01);
        assertEquals(author.y(), date.y(), 0.01);
        assertTrue(title.y() < layout.margins().top() - PdfHeaderFooter.GAP, "the header ends above the gap");
        assertTrue(title.y() > layout.margins().top() - PdfHeaderFooter.space(header), "and starts below its line");
        float textEnd = layout.paperHeight() - layout.margins().bottom(); // from the top of the page
        assertTrue(author.y() > textEnd + PdfHeaderFooter.GAP, "the footer starts below the gap");
        assertTrue(author.y() < textEnd + PdfHeaderFooter.space(header), "and ends above its line");
        float right = layout.paperWidth() - layout.margins().right() - PdfHeaderFooter.PADDING;
        assertEquals(right, date.x() + "1.2.2026".length() * PdfLayout.CHARACTER_WIDTH, 0.01);
        assertTrue(scriptPage.stream().noneMatch(run -> run.text().equals("1")), "no number below the text");
    }

    @Test
    void aFooterWithoutThePageNumberTakesItsPlace() throws IOException {
        TestPageLayout.HeaderFooter footer = ON.withFields(Map.of(PageLayout.HeaderFooter.Place.FOOTER_CENTER,
                PageLayout.HeaderFooter.Field.TITLE));
        List<Run> script = onPage(print(TITLED, footer, true, "file"), 3);
        Run title = find(script, "The Big Night");
        assertTrue(title.y() > find(script, "Hello.").y(), "below the text");
        assertTrue(script.stream().noneMatch(run -> run.text().equals("1") || run.text().startsWith("Page")));
    }

    @Test
    void withoutThePageNumberInTheHeaderItStaysAtTheBottom() throws IOException {
        TestPageLayout.HeaderFooter header = ON.withFields(Map.of(PageLayout.HeaderFooter.Place.HEADER_CENTER,
                PageLayout.HeaderFooter.Field.TITLE));
        List<Run> script = onPage(print(TITLED, header, true, "file"), 3);
        find(script, "The Big Night");
        assertTrue(find(script, "1").y() > find(script, "Hello.").y(), "below the text");
    }
}

