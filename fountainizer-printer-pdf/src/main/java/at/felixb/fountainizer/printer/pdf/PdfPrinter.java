package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.printer.ByteArrayPrinter;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.printer.pdf.pager.PagerController;

import java.io.IOException;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class PdfPrinter implements FilePrinter, ByteArrayPrinter {
    Options options;

    PdfPrinter(Options options) {
        this.options = Objects.requireNonNull(options);
    }

    public void setOptions(Options options) {
        this.options = Objects.requireNonNull(options);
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
        PageLayout.Margins margins = options.pageLayout().margins();
        PagerController controller = new PagerController(margins.left(), margins.right(), margins.top(),
                margins.bottom(), options);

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
