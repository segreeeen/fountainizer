package at.hsol.fountainizer.printer.pdf;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.printer.ByteArrayPrinter;
import at.hsol.fountainizer.core.api.printer.FilePrinter;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.printer.pdf.pager.PagerController;

import java.io.IOException;
import java.util.List;
import java.util.Map;

public class PdfPrinter implements FilePrinter, ByteArrayPrinter {
    /** Page margins in points (1/72 inch). Left and right also in {@link PdfLayout}. */
    static final float MARGIN_LEFT = 80;
    static final float MARGIN_RIGHT = 40;
    private static final float MARGIN_TOP = 60;
    private static final float MARGIN_BOTTOM = 80;

    Options options;

    PdfPrinter(PdfOptions options) {
        this.options = options;
        if (options == null)
            this.options = new PdfOptions();
    }

    public void setOptions(Options options) {
        this.options = options;
        if (options == null)
            this.options = new PdfOptions();
    }

    @Override
    public byte[] printToBytes(ParserResult parserResult) throws IOException {
        return layOut(parserResult).createPDF();
    }

    @Override
    public void printToFile(ParserResult parserResult, String fileName) throws IOException {
        layOut(parserResult).createPDF(fileName);
    }

    /**
     * Puts title page, character page and the script on pages, ready to be saved. Title page and character page are
     * printed as set in the options, but only if the script has a title page or characters: a pager always starts
     * with a page, so an unused one would add an empty page.
     */
    private PagerController layOut(ParserResult parserResult) throws IOException {
        PagerController controller = new PagerController(MARGIN_LEFT, MARGIN_RIGHT, MARGIN_TOP, MARGIN_BOTTOM, options);

        Map<LineType, List<Line>> titlePage = parserResult.content().getTitlepageLines();
        if (options.printTitlePage() && !titlePage.isEmpty()) {
            controller.getPager(PagerController.PagerType.TITLE_PAGER).printContent(titlePage);
        }
        List<? extends CharacterInfo> characters = parserResult.metaData().getCharacters();
        if (options.printCharacterPage() && !characters.isEmpty()) {
            controller.getPager(PagerController.PagerType.CHARACTER_PAGER).printContent(characters);
        }
        controller.getPager(PagerController.PagerType.STANDARD_PAGER).printContent(parserResult.content());
        return controller;
    }
}
