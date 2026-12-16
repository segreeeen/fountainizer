package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The PDF follows the page layout of the options: paper, margins, spacing and alignment of the elements. */
class PdfPageLayoutTest {

    private static final float INCH = 72;
    private static final float CHARACTER = PdfLayout.CHARACTER_WIDTH;

    private static final String SCRIPT = """
            INT. HOUSE - DAY

            Jim sits.

            JIM
            (quietly)
            Hello.

            CUT TO:

            > THE END <
            """;

    /** Where the first character of each text run of the first page is, by its text. */
    private record Page(float width, float height, Map<String, Float> x) {
    }

    private static Page print(PageLayout layout) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setPrintTakeNumbers(false);
        options.setPageLayout(layout);
        ParserResult parsed = FountainParserFactory.create(options).parse(SCRIPT);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            Map<String, Float> x = new HashMap<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    x.put(text.strip(), positions.getFirst().getXDirAdj());
                }
            };
            stripper.getText(pdf);
            return new Page(pdf.getPage(0).getMediaBox().getWidth(), pdf.getPage(0).getMediaBox().getHeight(), x);
        }
    }

    @Test
    void hollywoodOnLetter() throws IOException {
        Page page = print(TestPageLayout.of(TestPageLayout.Template.HOLLYWOOD, PageLayout.Paper.LETTER));
        assertEquals(612, page.width(), 0.01);
        assertEquals(792, page.height(), 0.01);
        assertEquals(1.5F * INCH, page.x().get("INT. HOUSE - DAY"), 0.01);
        assertEquals(1.5F * INCH, page.x().get("Jim sits."), 0.01);
        assertEquals(3.7F * INCH, page.x().get("JIM"), 0.01);
        assertEquals(3.1F * INCH, page.x().get("(quietly)"), 0.01);
        assertEquals(2.5F * INCH, page.x().get("Hello."), 0.01);
        // flush right at the end of the column, 1" before the edge of the paper
        assertEquals(612 - INCH - "CUT TO:".length() * CHARACTER, page.x().get("CUT TO:"), 0.01);
        // centered in the column
        float column = 1.5F * INCH + (612 - 2.5F * INCH) / 2;
        assertEquals(column - "THE END".length() * CHARACTER / 2, page.x().get("THE END"), 0.01);
    }

    @Test
    void hollywoodOnA4KeepsThePlacesFromTheLeft() throws IOException {
        Page page = print(TestPageLayout.of(TestPageLayout.Template.HOLLYWOOD, PageLayout.Paper.A4));
        assertEquals(595.28, page.width(), 0.01);
        assertEquals(841.89, page.height(), 0.01);
        assertEquals(3.7F * INCH, page.x().get("JIM"), 0.01);
        assertEquals(2.5F * INCH, page.x().get("Hello."), 0.01);
        assertEquals(595.28F - INCH - "CUT TO:".length() * CHARACTER, page.x().get("CUT TO:"), 0.01);
    }

    @Test
    void ownMarginsAndSpacing() throws IOException {
        TestPageLayout layout = TestPageLayout.standard()
                .withMargins(new TestPageLayout.Margins(50, 50, 50, 100))
                .withSpacing(LineType.CHARACTER, new TestPageLayout.Spacing(30, 0, 0, 0, PageLayout.Alignment.LEFT));
        Page page = print(layout);
        assertEquals(100, page.x().get("Jim sits."), 0.01);
        assertEquals(130, page.x().get("JIM"), 0.01);
    }
}
