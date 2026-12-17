package at.felixb.fountainizer.ui.editorui.preview;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.ui.editorui.common.TextResources;
import at.felixb.fountainizer.ui.editorui.print.PrintOptions;
import at.felixb.fountainizer.ui.editorui.print.Printers;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;


/**
 * The HTML page of the preview: the script as fountainizer-printer-html prints it, plus a small script that marks
 * the line of the editor's cursor ({@code preview.js}).
 * <p>
 * The preview shows what an export of the script contains: it follows the options of the script.
 */
public final class PreviewDocument {

    private static final String PREVIEW_SCRIPT = TextResources.read(PreviewDocument.class, "preview.js");
    private static final String PREVIEW_STYLE = TextResources.read(PreviewDocument.class, "preview.css");
    private static final String BODY_END = "</body>";

    private PreviewDocument() {
    }

    /**
     * Options for printing the preview of a script with these options, in HTML or as PDF; see
     * {@link ScriptOptions#forPreview()}.
     *
     * @param scriptName the name in the header of the pages where the script has no title; null for none
     */
    public static PrintOptions previewOptions(ScriptOptions scriptOptions, String scriptName) {
        return scriptOptions.forPreview().toOptions(scriptName);
    }

    /**
     * The complete page for a script; {@code scriptName} is the name in the header of the pages where the script has
     * no title, null for none.
     */
    public static String html(ParserResult script, ScriptOptions scriptOptions, String scriptName) {
        PrintOptions options = previewOptions(scriptOptions, scriptName);
        String printed = Printers.htmlString(options).printToString(script);
        String additions = "<style>" + PREVIEW_STYLE + "</style><script>" + PREVIEW_SCRIPT + "</script>";
        int bodyEnd = printed.lastIndexOf(BODY_END);
        return bodyEnd < 0
                ? printed + additions
                : printed.substring(0, bodyEnd) + additions + printed.substring(bodyEnd);
    }
}
