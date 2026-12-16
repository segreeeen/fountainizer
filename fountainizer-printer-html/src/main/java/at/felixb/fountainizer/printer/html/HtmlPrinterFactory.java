package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.printer.StringPrinter;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;

import java.util.List;

/**
 * Makes HTML printers. A printer prints the title page, the script and the pages its caller adds
 * ({@link AddedPages}), each where its place says.
 */
public class HtmlPrinterFactory {
    /** A printer that writes files, without added pages. */
    public static FilePrinter createFilePrinter(Options options) {
        return new HtmlPrinter(options);
    }

    /** A printer that writes files, with {@code added} printed in the order given. */
    public static FilePrinter createFilePrinter(Options options, List<? extends AddedPages> added) {
        return new HtmlPrinter(options, added);
    }

    /** A printer that gives the page as a string, without added pages. */
    public static StringPrinter createStringPrinter(Options options) {
        return new HtmlPrinter(options);
    }

    /** A printer that gives the page as a string, with {@code added} printed in the order given. */
    public static StringPrinter createStringPrinter(Options options, List<? extends AddedPages> added) {
        return new HtmlPrinter(options, added);
    }
}
