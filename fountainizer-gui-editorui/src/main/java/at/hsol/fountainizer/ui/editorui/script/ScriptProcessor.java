package at.hsol.fountainizer.ui.editorui.script;

import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.parser.FountainParserFactory;
import at.hsol.fountainizer.ui.editorui.editor.ScriptHighlighter;
import at.hsol.fountainizer.ui.editorui.editor.StyledSpan;
import at.hsol.fountainizer.ui.editorui.preview.PreviewDocument;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;

import java.util.List;

/**
 * Turns the text of the editor into everything that is shown for it. The text is parsed once; highlighting and
 * preview use the same result.
 */
public final class ScriptProcessor {

    /** What is shown for one version of the text. */
    public record ProcessedScript(List<StyledSpan> highlighting, ParserResult parsed, ScriptOptions options) {

        /** The preview page; made only when asked for, because the preview is not updated on every key. */
        String previewHtml() {
            return PreviewDocument.html(parsed, options);
        }
    }

    private final ScriptHighlighter highlighter = new ScriptHighlighter();

    /** Parsed with the options of the script (spec, 4.17): they decide how the characters are sorted. */
    public ProcessedScript process(String text) {
        return process(text, text);
    }

    /**
     * {@code text} as the editor shows it, parsed as {@code file}: the text with what the editor keeps apart, the
     * block of characters at its end (spec, 6.11). The highlighting is of {@code text}.
     */
    public ProcessedScript process(String text, String file) {
        ScriptOptions options = ScriptOptions.of(text);
        Parser parser = FountainParserFactory.create(PreviewDocument.previewOptions(options));
        ParserResult parsed = parser.parse(file);
        return new ProcessedScript(highlighter.highlight(text, parsed.content()), parsed, options);
    }
}
