package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.printer.ByteArrayPrinter;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.printer.StringPrinter;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;
import at.felixb.fountainizer.printer.html.HtmlPrinterFactory;
import at.felixb.fountainizer.printer.pdf.PdfPrinterFactory;

import java.util.List;

/**
 * The one place the editor gets its printers from, for the export and both previews. Every printer gets the pages
 * the editor adds to a print ({@link #added}), so export and preview always look the same.
 */
public final class Printers {

    private Printers() {
    }

    /** A PDF printer that writes files. */
    public static FilePrinter pdfFile(Options options) {
        return PdfPrinterFactory.createFilePrinter(options, added(options));
    }

    /** A PDF printer that gives the PDF as bytes. */
    public static ByteArrayPrinter pdfBytes(Options options) {
        return PdfPrinterFactory.createByteArrayPrinter(options, added(options));
    }

    /** An HTML printer that writes files. */
    public static FilePrinter htmlFile(Options options) {
        return HtmlPrinterFactory.createFilePrinter(options, added(options));
    }

    /** An HTML printer that gives the page as a string. */
    public static StringPrinter htmlString(Options options) {
        return HtmlPrinterFactory.createStringPrinter(options, added(options));
    }

    /** The pages the editor adds to every print: the character page, as {@code options} want it. */
    static List<AddedPages> added(Options options) {
        return List.of(new CharacterPage(options));
    }
}
