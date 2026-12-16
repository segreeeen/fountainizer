package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.printer.ByteArrayPrinter;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.printer.pdf.pager.PagerController;

import java.io.IOException;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public class PdfPrinter implements FilePrinter, ByteArrayPrinter {
    Options options;
    /** The pages the caller adds, in the order they were given. */
    private final List<? extends AddedPages> added;

    /** A printer without added pages. */
    PdfPrinter(Options options) {
        this(options, List.of());
    }

    PdfPrinter(Options options, List<? extends AddedPages> added) {
        this.options = Objects.requireNonNull(options);
        this.added = List.copyOf(added);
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
     * Puts the title page, the added pages and the script on pages, ready to be saved: the title page, then the added
     * pages that go after it, then the script, then the added pages that go after the script. The title page is
     * printed as set in the options, but only if the script has one, and added pages only if there are any: a pager
     * always starts with a page, so an unused one would add an empty page.
     */
    private PagerController layOut(ParserResult parserResult) throws IOException {
        PageLayout.Margins margins = options.pageLayout().margins();
        PagerController controller = new PagerController(margins.left(), margins.right(), margins.top(),
                margins.bottom(), options);

        Map<LineType, List<Line>> titlePage = parserResult.content().getTitlepageLines();
        if (options.printTitlePage() && !titlePage.isEmpty()) {
            controller.getPager(PagerController.PagerType.TITLE_PAGER).printContent(titlePage);
        }
        printAdded(controller, Place.AFTER_TITLE_PAGE, parserResult);
        controller.getPager(PagerController.PagerType.STANDARD_PAGER).printContent(parserResult.content());
        printAdded(controller, Place.AFTER_SCRIPT, parserResult);
        return controller;
    }

    /** Prints the added pages that go at {@code place}, if there are any. */
    private void printAdded(PagerController controller, Place place, ParserResult parserResult) throws IOException {
        List<PageContent> pages = new ArrayList<>();
        for (AddedPages pagesOfCaller : added) {
            if (pagesOfCaller.place() == place) {
                pages.addAll(pagesOfCaller.pages(parserResult));
            }
        }
        if (!pages.isEmpty()) {
            controller.addedPager().printContent(pages);
        }
    }
}
