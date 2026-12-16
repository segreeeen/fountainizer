package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The title page is printed when set in the options and added pages when there are any, but never as empty pages.
 */
class PdfPagesTest {

    private static final String WITH_TITLE = """
            Title: Big Fish

            INT. HOUSE - DAY

            JIM
            Hello.
            """;

    private static final String WITHOUT_TITLE = "Just some action.";

    private static int pageCount(String script, boolean titlePage, List<TestPages.TestAdded> added)
            throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(titlePage);
        ParserResult parsed = FountainParserFactory.create(options).parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options, added)
                .printToBytes(parsed))) {
            return pdf.getNumberOfPages();
        }
    }

    @Test
    void titlePageAddedPageAndScript() throws IOException {
        assertEquals(3, pageCount(WITH_TITLE, true, TestPages.onePage()));
    }

    @Test
    void pagesCanBeSwitchedOff() throws IOException {
        assertEquals(1, pageCount(WITH_TITLE, false, List.of()));
    }

    @Test
    void noEmptyTitlePageOrAddedPage() throws IOException {
        assertEquals(1, pageCount(WITHOUT_TITLE, true, List.of(TestPages.added(Place.AFTER_TITLE_PAGE))));
    }

    @Test
    void theOnlyPageIsTheScript() throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(true);
        ParserResult parsed = FountainParserFactory.create(options).parse(WITHOUT_TITLE);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            assertTrue(new PDFTextStripper().getText(pdf).contains("Just some action."));
        }
    }
}
