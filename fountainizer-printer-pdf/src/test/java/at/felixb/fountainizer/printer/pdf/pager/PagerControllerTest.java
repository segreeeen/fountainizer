package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.printer.pdf.TestOptions;

import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** Every pager has its own PDF document; creating the PDF closes them, as bytes and as a file. */
class PagerControllerTest {

    private static StandardPager printScript(PagerController controller) throws IOException {
        ParserResult parsed = FountainParserFactory.create(new TestOptions()).parse("Just some action.");
        StandardPager pager = controller.getPager(PagerController.PagerType.STANDARD_PAGER);
        pager.printContent(parsed.content());
        return pager;
    }

    @Test
    void createPdfAsBytesClosesThePagers() throws IOException {
        PagerController controller = new PagerController(80, 40, 60, 80, new TestOptions());
        StandardPager pager = printScript(controller);
        controller.createPDF();
        assertTrue(pager.getDoc().getDocument().isClosed());
    }

    @Test
    void createPdfAsFileClosesThePagers() throws IOException {
        PagerController controller = new PagerController(80, 40, 60, 80, new TestOptions());
        StandardPager pager = printScript(controller);
        Path file = Files.createTempFile("fountainizer", ".pdf");
        try {
            controller.createPDF(file.toString());
        } finally {
            Files.deleteIfExists(file);
        }
        assertTrue(pager.getDoc().getDocument().isClosed());
    }
}
