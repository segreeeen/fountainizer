package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.printer.ByteArrayPrinter;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;

import java.util.List;

/**
 * Makes PDF printers. A printer prints the title page, the script and the pages its caller adds
 * ({@link AddedPages}), each where its place says.
 */
public class PdfPrinterFactory {
    /** A printer that writes files, without added pages. */
    public static FilePrinter createFilePrinter(Options options) {
        return new PdfPrinter(options);
    }

    /** A printer that writes files, with {@code added} printed in the order given. */
    public static FilePrinter createFilePrinter(Options options, List<? extends AddedPages> added) {
        return new PdfPrinter(options, added);
    }

    /** A printer that gives the PDF as bytes, without added pages. */
    public static ByteArrayPrinter createByteArrayPrinter(Options options) {
        return new PdfPrinter(options);
    }

    /** A printer that gives the PDF as bytes, with {@code added} printed in the order given. */
    public static ByteArrayPrinter createByteArrayPrinter(Options options, List<? extends AddedPages> added) {
        return new PdfPrinter(options, added);
    }
}
