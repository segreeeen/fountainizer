package at.hsol.fountainizer.web.fountain;

import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.parser.FountainParserFactory;
import at.hsol.fountainizer.printer.pdf.PdfOptions;
import at.hsol.fountainizer.printer.pdf.PdfPrinterFactory;
import org.springframework.stereotype.Service;

import java.io.IOException;

@Service
public class FountainService {

    public byte[] createPdf(String fountainText) throws IOException {
        PdfOptions options = new PdfOptions();
        Parser parser = FountainParserFactory.create(options);
        ParserResult result = parser.parse(fountainText);
        // Off by default in Options; print it whenever the script has one.
        options.setPrintTitlePage(!result.content().getTitlepageLines().isEmpty());
        return PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(result);
    }
}
