package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.printer.StringPrinter;

public class HtmlPrinterFactory {
    public static FilePrinter createFilePrinter(Options options) {
        return new HtmlPrinter((HtmlOptions) options);
    }

    public static StringPrinter createStringPrinter(Options options) {
        return new HtmlPrinter((HtmlOptions) options);
    }
}
