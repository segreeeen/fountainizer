package at.felixb.fountainizer.ui.editorui.preview;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.printer.pdf.PdfOptions;
import at.felixb.fountainizer.printer.pdf.PdfPrinterFactory;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.script.Parsers;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The PDF of a script for the preview, as fountainizer-printer-pdf prints it with the options of the script.
 * Pages are rendered as images
 * one at a time, when they are shown.
 * <p>
 * Not thread-safe: create it on any thread, then use it from one thread only. Close it when it is replaced.
 */
final class PdfPreviewDocument implements AutoCloseable {

    private final PDDocument document;
    private final PDFRenderer renderer;

    private PdfPreviewDocument(PDDocument document) {
        this.document = document;
        this.renderer = new PDFRenderer(document);
    }

    /**
     * Parses and prints the script. Takes a while for long scripts (about 300 ms for 155 pages).
     *
     * @param scriptName the name in the header of the pages where the script has no title; null for none
     */
    static PdfPreviewDocument of(String text, String scriptName) throws IOException {
        // as the HTML preview: without marked characters
        PdfOptions options = ScriptOptions.of(text).withoutMarks().applyTo(new PdfOptions());
        options.setScriptName(scriptName);
        ParserResult parsed = Parsers.create(options).parse(text);
        byte[] pdf = PdfPrinterFactory.createByteArrayPrinter(options).printToBytes(parsed);
        return new PdfPreviewDocument(PDDocument.load(pdf));
    }

    int pageCount() {
        return document.getNumberOfPages();
    }

    BufferedImage renderPage(int pageIndex, float dpi) throws IOException {
        return renderer.renderImageWithDPI(pageIndex, dpi);
    }

    @Override
    public void close() throws IOException {
        document.close();
    }
}
