package at.hsol.fountainizer.printer.pdf;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.printer.ByteArrayPrinter;
import at.hsol.fountainizer.core.api.printer.FilePrinter;
import at.hsol.fountainizer.printer.pdf.pager.CharacterPager;
import at.hsol.fountainizer.printer.pdf.pager.PagerController;
import at.hsol.fountainizer.printer.pdf.pager.StandardPager;
import at.hsol.fountainizer.printer.pdf.pager.TitlePager;

import java.io.IOException;

public class PdfPrinter implements FilePrinter, ByteArrayPrinter {
    /** Page margins in points (1/72 inch). */
    private static final float MARGIN_LEFT = 80;
    private static final float MARGIN_RIGHT = 40;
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

    /** Puts title page, character page (both as set in the options) and the script on pages, ready to be saved. */
    private PagerController layOut(ParserResult parserResult) throws IOException {
        PagerController controller = new PagerController(MARGIN_LEFT, MARGIN_RIGHT, MARGIN_TOP, MARGIN_BOTTOM, options);
        StandardPager scriptPager = controller.getPager(PagerController.PagerType.STANDARD_PAGER);
        TitlePager titlePager = controller.getPager(PagerController.PagerType.TITLE_PAGER);
        CharacterPager characterPager = controller.getPager(PagerController.PagerType.CHARACTER_PAGER);
        if (options.printTitlePage()) {
            titlePager.printContent(parserResult.content().getTitlepageLines());
        }
        if (options.printCharacterPage()) {
            characterPager.printContent(parserResult.metaData().getCharacters());
        }
        scriptPager.printContent(parserResult.content());
        return controller;
    }
}
