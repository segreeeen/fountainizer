package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.parser.FountainParserFactory;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.apache.pdfbox.text.TextPosition;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Lines of the types of parser extensions are printed with their spacing from the page layout. */
class PdfCustomLineTypeTest {

    private static final TestPageLayout.Spacing INDENTED = new TestPageLayout.Spacing(100, 0, 0, 0,
            PageLayout.Alignment.LEFT);

    private static final CustomLineType SOUND = CustomLineTypeBuilder.lineType("radio.sound", "Sound").build();
    private static final CustomLineType MUSIC = CustomLineTypeBuilder.lineType("radio.music", "Music").spacing(INDENTED)
            .build();

    /** "SOUND: …" is a sound, "MUSIC: …" is music; the markers are not printed. */
    private static final ParserExtension RADIO = ParserExtensionBuilder.extension("radio").lineType(SOUND)
            .lineType(MUSIC)
            .lineRule(LineRule.Place.BEFORE_BUILTIN, line -> {
                if (line.text().startsWith("SOUND:")) {
                    return Optional.of(line.match(SOUND, 6));
                }
                return line.text().startsWith("MUSIC:") ? Optional.of(line.match(MUSIC, 6)) : Optional.empty();
            })
            .build();

    private static final String SCRIPT = """
            Jim sits.

            SOUND: A door creaks.

            MUSIC: A slow waltz.
            """;

    /** Where the first character of each text run of the first page is, by its text. */
    private static Map<String, Float> print(PageLayout layout) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(false);
        options.setPrintTakeNumbers(false);
        options.setPageLayout(layout);
        ParserResult parsed = FountainParserFactory.create(options, List.of(RADIO)).parse(SCRIPT);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            Map<String, Float> x = new HashMap<>();
            PDFTextStripper stripper = new PDFTextStripper() {
                @Override
                protected void writeString(String text, List<TextPosition> positions) {
                    x.put(text.strip(), positions.getFirst().getXDirAdj());
                }
            };
            stripper.getText(pdf);
            return x;
        }
    }

    @Test
    void aCustomLineHasTheSpacingOfItsTypeOrOfAction() throws IOException {
        TestPageLayout layout = TestPageLayout.standard();
        Map<String, Float> x = print(layout);
        float left = layout.margins().left();
        assertEquals(x.get("Jim sits."), x.get("A door creaks."), 0.01); // as action
        assertEquals(left + 100, x.get("A slow waltz."), 0.01); // the spacing of its type
    }

    @Test
    void theLayoutMayChangeTheSpacingOfACustomType() throws IOException {
        TestPageLayout layout = TestPageLayout.standard().withCustomSpacing("radio.music",
                new TestPageLayout.Spacing(30, 0, 0, 0, PageLayout.Alignment.LEFT));
        assertEquals(layout.margins().left() + 30, print(layout).get("A slow waltz."), 0.01);
    }
}
