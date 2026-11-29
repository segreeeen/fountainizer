package at.hsol.fountainizer.core.api.printer;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;

import java.io.IOException;

public interface ByteArrayPrinter {
    void setOptions(Options paramOptions);
    byte[] printToBytes(ParserResult parserResult) throws IOException;
}
