package at.felixb.fountainizer.core.api.printer;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;

import java.io.IOException;

public interface ByteArrayPrinter {
    void setOptions(Options paramOptions);
    byte[] printToBytes(ParserResult parserResult) throws IOException;
}
