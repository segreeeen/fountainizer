package at.felixb.fountainizer.core.api.printer;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;

public interface StringPrinter {
    void setOptions(Options paramOptions);
    String printToString(ParserResult parserResult);
}
