package at.hsol.fountainizer.printer.pdf;

import at.hsol.fountainizer.core.api.types.LineType;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDTrueTypeFont;
import org.apache.pdfbox.pdmodel.font.encoding.WinAnsiEncoding;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The layout of the print, as other programs see it. */
class PdfLayoutTest {

    @Test
    void indentsOfTheLineTypes() {
        assertEquals(new PdfLayout.Indent(80, 0, 15, PdfLayout.Alignment.LEFT), PdfLayout.indent(LineType.HEADING));
        assertEquals(new PdfLayout.Indent(40, 80, 0.2F, PdfLayout.Alignment.LEFT),
                PdfLayout.indent(LineType.DIALOGUE));
        assertEquals(PdfLayout.Alignment.RIGHT, PdfLayout.indent(LineType.TRANSITION).alignment());
        assertEquals(PdfLayout.Alignment.CENTER, PdfLayout.indent(LineType.CENTERED).alignment());
        assertEquals(PdfLayout.Alignment.CENTER, PdfLayout.indent(LineType.LYRICS).alignment());
        for (LineType type : LineType.values()) {
            PdfLayout.indent(type); // every type has one
        }
    }

    @Test
    void columnOfAUsLetterPage() {
        assertEquals(612, PdfLayout.PAGE_WIDTH);
        assertEquals(492, PdfLayout.COLUMN_WIDTH);
    }

    @Test
    void characterWidthIsTheOneOfTheFont() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDTrueTypeFont font = PDTrueTypeFont.load(document,
                    PdfPrinter.class.getResourceAsStream("fonts/CourierPrime.ttf"), WinAnsiEncoding.INSTANCE);
            assertEquals(PdfLayout.CHARACTER_WIDTH, font.getStringWidth("M") / 1000 * PdfLayout.FONT_SIZE, 0.001);
            assertEquals(PdfLayout.CHARACTER_WIDTH, font.getStringWidth("i") / 1000 * PdfLayout.FONT_SIZE, 0.001);
        }
    }
}
