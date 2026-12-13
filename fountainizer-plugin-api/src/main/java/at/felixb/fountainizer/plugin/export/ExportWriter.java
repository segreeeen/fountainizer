package at.felixb.fountainizer.plugin.export;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;

import java.io.IOException;

/**
 * Writes a parsed script in a format of its own. The printers of Fountainizer fit directly:
 * {@code (parsed, options) -> { printer.setOptions(options); return printer.printToBytes(parsed); }}.
 */
@FunctionalInterface
public interface ExportWriter {

    /**
     * The content of the file.
     *
     * @param parsed  the script, parsed with every active parser extension, as for the PDF
     * @param options what the user chose to print: title page, character page, take numbers, page numbers, the
     *                order of the characters and the highlighted character. A copy of its own for each format.
     */
    byte[] write(ParserResult parsed, Options options) throws IOException;
}
