package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.parser.FountainParserFactory;
import at.hsol.fountainizer.printer.pdf.PdfOptions;
import at.hsol.fountainizer.printer.pdf.PdfPrinterFactory;
import org.apache.pdfbox.pdmodel.PDDocument;
import org.apache.pdfbox.rendering.PDFRenderer;

import java.awt.image.BufferedImage;
import java.io.IOException;

/**
 * The PDF of a script for the preview, as fountainizer-printer-pdf prints it with the export defaults, plus title
 * page and character page (see {@link PreviewDocument#showTitleAndCharacterPage}). Pages are rendered as images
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

    /** Parses and prints the script. Takes a while for long scripts (about 300 ms for 155 pages). */
    static PdfPreviewDocument of(String text) throws IOException {
        PdfOptions options = new PdfOptions();
        options.setPageLayout(Theme.pageLayout());
        PreviewDocument.showTitleAndCharacterPage(options);
        ParserResult parsed = FountainParserFactory.create(options).parse(text);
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
