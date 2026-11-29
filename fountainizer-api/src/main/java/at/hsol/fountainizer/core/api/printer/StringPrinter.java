package at.hsol.fountainizer.core.api.printer;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;

public interface StringPrinter {
    void setOptions(Options paramOptions);
    String printToString(ParserResult parserResult);
}
