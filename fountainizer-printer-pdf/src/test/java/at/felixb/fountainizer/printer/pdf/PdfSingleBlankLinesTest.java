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
import static org.junit.jupiter.api.Assertions.assertNotEquals;

/** With single blank lines chosen, empty lines that follow one another are printed as one. */
class PdfSingleBlankLinesTest {

    /** Every printed line of the first page with where it stands from the top. */
    private static Map<String, Float> linesOf(String script, boolean single) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setSingleBlankLines(single);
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
    void emptyLinesInARowBecomeOne() throws IOException {
        String gaps = "INT. HOUSE - DAY\n\n\n\nJim sits.\n\n\nAnn waits.\n";
        String single = "INT. HOUSE - DAY\n\nJim sits.\n\nAnn waits.\n";
        assertEquals(linesOf(single, false), linesOf(gaps, true));
        assertNotEquals(linesOf(single, false), linesOf(gaps, false));
    }

    @Test
    void aCommentKeepsTheEmptyLinesAroundItApart() throws IOException {
        String script = "INT. HOUSE - DAY\n\n/* old */\n\nJim sits.\n";
        assertEquals(linesOf(script, false), linesOf(script, true));
    }
}
