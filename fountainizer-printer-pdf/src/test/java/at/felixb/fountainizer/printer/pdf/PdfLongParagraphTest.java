package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A paragraph longer than the rest of its page goes on at the top of the next page. */
class PdfLongParagraphTest {

    @Test
    void aLongSpeechGoesOnOnTheNextPage() throws IOException {
        StringBuilder script = new StringBuilder("INT. HOUSE - DAY\n\nJIM\n");
        for (int i = 1; i <= 400; i++) {
            script.append("word").append(i).append(' ');
        }
        script.append("END\n");
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        ParserResult parsed = FountainParserFactory.create().parse(script.toString());
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            assertTrue(pdf.getNumberOfPages() >= 2, "the speech goes on on a second page");
            float bottom = options.pageLayout().margins().bottom();
            for (int page = 1; page <= pdf.getNumberOfPages(); page++) {
                float height = pdf.getPage(page - 1).getMediaBox().getHeight();
                int number = page;
                PDFTextStripper stripper = new PDFTextStripper() {
                    @Override
                    protected void writeString(String text, List<TextPosition> positions) {
                        // the page number stands in the bottom margin; the speech must not
                        if (text.contains("word")) {
                            float fromBottom = height - positions.getFirst().getYDirAdj();
                            assertTrue(fromBottom >= bottom, "page " + number + ": \"" + text + "\" in the margin");
                        }
                    }
                };
                stripper.setStartPage(page);
                stripper.setEndPage(page);
                stripper.getText(pdf);
            }
            String text = new PDFTextStripper().getText(pdf);
            assertTrue(text.contains("word1 ") && text.contains("word400") && text.contains("END"), "every word");
            assertEquals(1, text.split("word232 ", -1).length - 1, "no word twice");
        }
    }
}
