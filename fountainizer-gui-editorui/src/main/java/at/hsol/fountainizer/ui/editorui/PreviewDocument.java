package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.printer.html.HtmlOptions;
import at.hsol.fountainizer.printer.html.HtmlPrinterFactory;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The HTML page of the preview: the script as fountainizer-printer-html prints it, plus a small script that marks
 * the line of the editor's cursor ({@code preview.js}).
 * <p>
 * The preview always shows the title page and the character page, whatever the export options are: that is how a
 * script should normally look.
 */
final class PreviewDocument {

    private static final String PREVIEW_SCRIPT = readResource("preview.js");
    private static final String PREVIEW_STYLE = readResource("preview.css");
    private static final String BODY_END = "</body>";

    private PreviewDocument() {
    }

    /** Options for parsing the preview: the export defaults. */
    static HtmlOptions previewOptions() {
        return new HtmlOptions(false);
    }

    /**
     * Sets the options of a preview: title page and character page are always shown, but only if the script has a
     * title page or characters; the PDF printer would print an empty page otherwise.
     */
    static void showTitleAndCharacterPage(Options options, ParserResult script) {
        options.setPrintTitlePage(!script.content().getTitlepageLines().isEmpty());
        options.setPrintCharacterPage(!script.metaData().getCharacters().isEmpty());
    }

    /** The complete page for a script parsed with {@link #previewOptions()}. */
    static String html(ParserResult script) {
        HtmlOptions options = previewOptions();
        showTitleAndCharacterPage(options, script);
        String printed = HtmlPrinterFactory.createStringPrinter(options).printToString(script);
        String additions = "<style>" + PREVIEW_STYLE + "</style><script>" + PREVIEW_SCRIPT + "</script>";
        int bodyEnd = printed.lastIndexOf(BODY_END);
        return bodyEnd < 0
                ? printed + additions
                : printed.substring(0, bodyEnd) + additions + printed.substring(bodyEnd);
    }

    private static String readResource(String name) {
        try (InputStream in = PreviewDocument.class.getResourceAsStream(name)) {
            if (in == null) {
                throw new IllegalStateException(name + " is missing");
            }
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
