package at.hsol.fountainizer.printer.pdf;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.printer.ByteArrayPrinter;
import at.hsol.fountainizer.core.api.printer.FilePrinter;
import at.hsol.fountainizer.printer.pdf.pager.CharacterPager;
import at.hsol.fountainizer.printer.pdf.pager.PagerController;
import at.hsol.fountainizer.printer.pdf.pager.StandardPager;
import at.hsol.fountainizer.printer.pdf.pager.TitlePager;

import java.io.IOException;

public class PdfPrinter implements FilePrinter, ByteArrayPrinter {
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
        PagerController controller = new PagerController(80.0F, 40.0F, 60.0F, 80.0F, this.options);
        StandardPager pager = controller.getPager(PagerController.PagerType.STANDARD_PAGER);
        TitlePager titlePager = controller.getPager(PagerController.PagerType.TITLE_PAGER);
        CharacterPager cPager = controller.getPager(PagerController.PagerType.CHARACTER_PAGER);
        if (this.options.printTitlePage())
            titlePager.printContent(parserResult.content().getTitlepageLines());
        if (this.options.printCharacterPage())
            cPager.printContent(parserResult.metaData().getCharacters());
        pager.printContent(parserResult.content());
        return controller.createPDF();
    }

    @Override
    public void printToFile(ParserResult parserResult, String fileName) throws IOException {
        PagerController controller = new PagerController(80.0F, 40.0F, 60.0F, 80.0F, this.options);
        StandardPager pager = controller.getPager(PagerController.PagerType.STANDARD_PAGER);
        TitlePager titlePager = controller.getPager(PagerController.PagerType.TITLE_PAGER);
        CharacterPager cPager = controller.getPager(PagerController.PagerType.CHARACTER_PAGER);
        if (this.options.printTitlePage())
            titlePager.printContent(parserResult.content().getTitlepageLines());
        if (this.options.printCharacterPage())
            cPager.printContent(parserResult.metaData().getCharacters());
        pager.printContent(parserResult.content());
        controller.createPDF(fileName);
    }
}
