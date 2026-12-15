package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.parser.Parser;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.ui.editorui.editor.CustomMarkupLook;
import at.felixb.fountainizer.ui.editorui.editor.ScriptHighlighter;
import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;
import at.felixb.fountainizer.ui.editorui.preview.PreviewDocument;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import java.util.List;

/**
 * Turns the text of the editor into everything that is shown for it. The text is parsed once; highlighting and
 * preview use the same result.
 */
public final class ScriptProcessor {

    /** What is shown for one version of the text. */
    public record ProcessedScript(List<StyledSpan> highlighting, ParserResult parsed, ScriptOptions options) {

        /**
         * The preview page; made only when asked for, because the preview is not updated on every key.
         *
         * @param scriptName the name of the script in the header where it has no title; null for none
         */
        String previewHtml(String scriptName) {
            return PreviewDocument.html(parsed, options, scriptName);
        }
    }

    private final ScriptHighlighter highlighter = new ScriptHighlighter();

    /** Parsed with the options of the script: they decide how the characters are sorted. */
    public ProcessedScript process(String text) {
        return process(text, text);
    }

    /**
     * {@code text} as the editor shows it, parsed as {@code file}: the text with what the editor keeps apart, the
     * block of characters at its end. The highlighting is of {@code text}.
     */
    public ProcessedScript process(String text, String file) {
        ScriptOptions options = ScriptOptions.of(file); // the options are in the block, which only the file has
        Parser parser = Parsers.create(PreviewDocument.previewOptions(options));
        ParserResult parsed = parser.parse(file);
        // read after parsing: if the extensions changed in between, the text is parsed and highlighted again
        List<InlineMarkup> markups = ParserExtensions.shared().customMarkups().stream()
                .map(CustomMarkupLook::markup).toList();
        return new ProcessedScript(highlighter.highlight(text, parsed.content(), markups), parsed, options);
    }
}
