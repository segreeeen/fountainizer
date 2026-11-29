package at.hsol.fountainizer.core.api.printer;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.core.api.parser.ParserResult;

import java.io.IOException;

public interface FilePrinter {
    void setOptions(Options paramOptions);

    void printToFile(ParserResult result, String outputFile) throws IOException;
}
