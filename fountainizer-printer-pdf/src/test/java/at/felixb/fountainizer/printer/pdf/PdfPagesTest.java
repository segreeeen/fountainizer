package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.text.PDFTextStripper;
import org.junit.jupiter.api.Test;

import java.io.IOException;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Title page and character page are printed when set in the options, but never as empty pages. */
class PdfPagesTest {

    private static final String WITH_TITLE_AND_CHARACTERS = """
            Title: Big Fish

            INT. HOUSE - DAY

            JIM
            Hello.
            """;

    private static final String WITHOUT_TITLE_AND_CHARACTERS = "Just some action.";

    private static int pageCount(String script, boolean titlePage, boolean characterPage) throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(titlePage);
        options.setPrintCharacterPage(characterPage);
        ParserResult parsed = FountainParserFactory.create(options).parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            return pdf.getNumberOfPages();
        }
    }

    @Test
    void titlePageCharacterPageAndScript() throws IOException {
        assertEquals(3, pageCount(WITH_TITLE_AND_CHARACTERS, true, true));
    }

    @Test
    void pagesCanBeSwitchedOff() throws IOException {
        assertEquals(1, pageCount(WITH_TITLE_AND_CHARACTERS, false, false));
    }

    @Test
    void noEmptyTitlePageOrCharacterPage() throws IOException {
        assertEquals(1, pageCount(WITHOUT_TITLE_AND_CHARACTERS, true, true));
    }

    @Test
    void characterPageListsTheDetailsChosen() throws IOException {
        String script = """
                INT. HOUSE - DAY

                JIM
                Hello.

                /* Fountainizer: Characters

                JIM
                Gender: male
                Traits: storyteller, charming
                Background: Grew up in Ashton.
                */
                """;
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(true);
        options.setCharacterPageDetails(java.util.EnumSet.of( // all are printed by default; here not the gender
                at.felixb.fountainizer.core.api.types.CharacterPageDetail.TRAITS,
                at.felixb.fountainizer.core.api.types.CharacterPageDetail.BACKGROUND));
        ParserResult parsed = FountainParserFactory.create(options).parse(script);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            PDFTextStripper stripper = new PDFTextStripper();
            stripper.setEndPage(1);
            String page = stripper.getText(pdf);
            assertTrue(page.contains("JIM") && page.contains("1 Take"), page);
            assertTrue(page.contains("storyteller, charming") && page.contains("Grew up in Ashton."), page);
            assertTrue(!page.contains("male"), "the gender is not chosen: " + page);
        }
    }

    @Test
    void theOnlyPageIsTheScript() throws IOException {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(true);
        ParserResult parsed = FountainParserFactory.create(options).parse(WITHOUT_TITLE_AND_CHARACTERS);
        try (PDDocument pdf = PDDocument.load(PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed))) {
            assertTrue(new PDFTextStripper().getText(pdf).contains("Just some action."));
        }
    }
}
