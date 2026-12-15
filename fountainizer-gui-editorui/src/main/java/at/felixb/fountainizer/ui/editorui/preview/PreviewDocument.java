package at.felixb.fountainizer.ui.editorui.preview;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.printer.html.HtmlOptions;
import at.felixb.fountainizer.printer.html.HtmlPrinterFactory;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * The HTML page of the preview: the script as fountainizer-printer-html prints it, plus a small script that marks
 * the line of the editor's cursor ({@code preview.js}).
 * <p>
 * The preview shows what an export of the script contains: it follows the options of the script.
 */
public final class PreviewDocument {

    private static final String PREVIEW_SCRIPT = readResource("preview.js");
    private static final String PREVIEW_STYLE = readResource("preview.css");
    private static final String BODY_END = "</body>";

    private PreviewDocument() {
    }

    /** Options for parsing a script without options of its own: the defaults, with the page layout of the settings. */
    public static HtmlOptions previewOptions() {
        return previewOptions(ScriptOptions.DEFAULTS);
    }

    /**
     * Options for parsing and printing the preview of a script with these options. The preview marks no characters:
     * which ones a file marks is decided only by the export, one script or one for each character.
     */
    public static HtmlOptions previewOptions(ScriptOptions scriptOptions) {
        return scriptOptions.withoutMarks().applyTo(new HtmlOptions(false));
    }

    /** The complete page for a script parsed with {@link #previewOptions(ScriptOptions)}. */
    public static String html(ParserResult script, ScriptOptions scriptOptions) {
        return html(script, scriptOptions, null);
    }

    /**
     * The complete page for a script parsed with {@link #previewOptions(ScriptOptions)}; {@code scriptName} is the
     * name in the header of the pages where the script has no title, null for none.
     */
    public static String html(ParserResult script, ScriptOptions scriptOptions, String scriptName) {
        HtmlOptions options = previewOptions(scriptOptions);
        options.setScriptName(scriptName);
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
