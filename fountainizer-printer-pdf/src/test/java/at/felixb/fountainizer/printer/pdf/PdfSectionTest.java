package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Sections and synopses are not printed and leave no gap of their own; forced action is printed without its mark.
 */
class PdfSectionTest {

    /** Every printed line of the first page with where it stands from the top. */
    private static Map<String, Float> linesOf(String script) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        ParserResult parsed = FountainParserFactory.create().parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            Map<String, Float> lines = new LinkedHashMap<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    lines.put(text.strip(), positions.getFirst().getYDirAdj());
                }
            };
            stripper.setEndPage(1);
            stripper.getText(pdf);
            return lines;
        }
    }

    @Test
    void sectionsAndSynopsesAreNotPrintedAndLeaveNoGap() throws IOException {
        Map<String, Float> without = linesOf("INT. HOUSE - DAY\n\nJim sits.\n\nINT. GARDEN - DAY\n\nAnn waits.\n");
        Map<String, Float> with = linesOf("""
                # Act 1

                = Jim comes home.

                INT. HOUSE - DAY

                Jim sits.

                ## The garden

                = Ann is there already.

                INT. GARDEN - DAY

                Ann waits.
                """);
        assertEquals(without, with);
    }

    @Test
    void forcedActionIsPrintedWithoutItsMark() throws IOException {
        Map<String, Float> lines = linesOf("Jim sits.\n\n!JIM\n");
        assertTrue(lines.containsKey("JIM"), lines.toString());
        assertFalse(lines.containsKey("!JIM"), lines.toString());
    }
}
