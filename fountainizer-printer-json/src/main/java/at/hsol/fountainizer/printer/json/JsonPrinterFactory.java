package at.hsol.fountainizer.printer.json;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.printer.StringPrinter;

public class JsonPrinterFactory {
    public static StringPrinter createStringPrinter(Options options) {
        return new JsonPrinter(options);
    }
}
