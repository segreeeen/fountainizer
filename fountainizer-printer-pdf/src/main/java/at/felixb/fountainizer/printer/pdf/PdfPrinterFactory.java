package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.printer.ByteArrayPrinter;
import at.felixb.fountainizer.core.api.printer.FilePrinter;

public class PdfPrinterFactory {
    public static FilePrinter createFilePrinter(Options options) {
        return new PdfPrinter((PdfOptions) options);
    }

    public static ByteArrayPrinter createByteArrayPrinter(Options options) {
        return new PdfPrinter((PdfOptions) options);
    }
}
