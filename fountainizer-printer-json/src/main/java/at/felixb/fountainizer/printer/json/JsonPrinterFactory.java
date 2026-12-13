package at.felixb.fountainizer.printer.json;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.printer.StringPrinter;

public class JsonPrinterFactory {
    public static StringPrinter createStringPrinter(Options options) {
        return new JsonPrinter(options);
    }
}
