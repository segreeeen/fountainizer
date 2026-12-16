package at.felixb.fountainizer.printer.pdf;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.pdmodel.font.PDTrueTypeFont;
import org.apache.pdfbox.pdmodel.font.encoding.WinAnsiEncoding;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The font of the print, as other programs see it. */
class PdfLayoutTest {

    @Test
    void characterWidthIsTheOneOfTheFont() throws IOException {
        try (PDDocument document = new PDDocument()) {
            PDTrueTypeFont font = PDTrueTypeFont.load(document,
                    PdfPrinter.class.getResourceAsStream("/courier-prime/CourierPrime.ttf"), WinAnsiEncoding.INSTANCE);
            assertEquals(PdfLayout.CHARACTER_WIDTH, font.getStringWidth("M") / 1000 * PdfLayout.FONT_SIZE, 0.001);
            assertEquals(PdfLayout.CHARACTER_WIDTH, font.getStringWidth("i") / 1000 * PdfLayout.FONT_SIZE, 0.001);
        }
    }
}
