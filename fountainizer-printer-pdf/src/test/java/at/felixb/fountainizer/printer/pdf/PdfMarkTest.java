package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.contentstream.operator.Operator;
import org.apache.pdfbox.cos.COSNumber;
import org.apache.pdfbox.pdfparser.PDFStreamParser;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** A marked character gets its colour behind its name in the line over a dialogue; each of a group its own. */
class PdfMarkTest {

    /** Courier Prime at 12 pt: every letter is as wide. */
    private static final float LETTER = 7.2F;

    /** A rectangle filled in a colour, as x, y, width and height, on the first page of the script. */
    private record Box(Rgb colour, float x, float width) {
    }

    private record Printed(List<Box> boxes, float lineX) {
    }

    private static Printed print(Map<String, Rgb> colours) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setNumbered(Set.of());
        options.setHighlightedCharacters(colours);
        ParserResult parsed = FountainParserFactory.create(options)
                .parse("INT. HOUSE - DAY\n\nALICE (V.O.) + BOB\nHello.\n");
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            List<Box> boxes = new ArrayList<>();
            PDFStreamParser parser = new PDFStreamParser(pdf.getPage(0));
            parser.parse();
            List<Object> operands = new ArrayList<>();
            Rgb colour = null;
            for (Object token : parser.getTokens()) {
                if (!(token instanceof Operator operator)) {
                    operands.add(token);
                    continue;
                }
                if (List.of("rg", "sc", "scn").contains(operator.getName()) && operands.size() == 3) {
                    colour = new TestRgb(Math.round(number(operands, 0) * 255), Math.round(number(operands, 1) * 255),
                            Math.round(number(operands, 2) * 255));
                } else if (operator.getName().equals("re")) {
                    boxes.add(new Box(colour, number(operands, 0), number(operands, 2)));
                }
                operands.clear();
            }
            float[] lineX = {Float.NaN};
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    if (text.startsWith("ALICE")) {
                        lineX[0] = positions.getFirst().getXDirAdj();
                    }
                }
            };
            stripper.setEndPage(1);
            stripper.getText(pdf);
            return new Printed(boxes, lineX[0]);
        }
    }

    private static float number(List<Object> operands, int index) {
        return ((COSNumber) operands.get(index)).floatValue();
    }

    @Test
    void eachMarkedNameWithItsExtensionInItsColour() throws IOException {
        Map<String, Rgb> colours = new LinkedHashMap<>();
        colours.put("bob", TestRgb.of("#c5e1a5"));
        colours.put("Alice", TestRgb.of("#fff59d"));
        Printed printed = print(colours);
        assertEquals(2, printed.boxes().size(), printed.toString());
        Box alice = printed.boxes().stream().filter(box -> box.colour().equals(TestRgb.of("#fff59d"))).findFirst()
                .orElseThrow();
        Box bob = printed.boxes().stream().filter(box -> box.colour().equals(TestRgb.of("#c5e1a5"))).findFirst()
                .orElseThrow();
        assertEquals(printed.lineX() - 1, alice.x(), 0.5); // "ALICE (V.O.)"
        assertEquals(12 * LETTER + 2, alice.width(), 0.5);
        assertEquals(printed.lineX() + 15 * LETTER - 1, bob.x(), 0.5); // after "ALICE (V.O.) + "
        assertEquals(3 * LETTER + 2, bob.width(), 0.5);
    }

    @Test
    void noMarkNoBox() throws IOException {
        Printed printed = print(Map.of());
        assertTrue(printed.boxes().isEmpty(), printed.toString());
    }
}
