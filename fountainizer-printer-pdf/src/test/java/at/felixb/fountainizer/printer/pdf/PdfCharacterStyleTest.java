package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** The name over a dialogue is set apart as the options say; the dialogue and the action stay as they are. */
class PdfCharacterStyleTest {

    /** The name of the font of each piece of text on the first page, by its text. */
    private static Map<String, String> fonts(Set<TextEmphasis> style) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setPrintTakeNumbers(false);
        options.setCharacterStyle(style);
        ParserResult parsed = FountainParserFactory.create(options).parse("Jim sits.\n\nJIM (V.O.)\nHello.\n");
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            Map<String, String> fonts = new HashMap<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    fonts.put(text.strip(), positions.getFirst().getFont().getName());
                }
            };
            stripper.getText(pdf);
            return fonts;
        }
    }

    @Test
    void theCharacterLineIsBoldAndItalic() throws IOException {
        Map<String, String> plain = fonts(Set.of());
        Map<String, String> styled = fonts(Set.of(TextEmphasis.BOLD, TextEmphasis.ITALIC));
        assertEquals(plain.get("Hello."), styled.get("Hello."));
        assertEquals(plain.get("Jim sits."), styled.get("Jim sits."));
        assertEquals(plain.get("Jim sits."), plain.get("JIM (V.O.)"));
        String font = styled.get("JIM (V.O.)").toLowerCase();
        assertEquals(true, font.contains("bold") && (font.contains("italic") || font.contains("oblique")), font);
    }
}
