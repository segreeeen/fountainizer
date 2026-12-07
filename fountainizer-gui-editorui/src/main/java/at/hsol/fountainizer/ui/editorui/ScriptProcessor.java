package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.parser.FountainParserFactory;

import java.util.List;

/**
 * Turns the text of the editor into everything that is shown for it. The text is parsed once; highlighting and
 * preview use the same result.
 */
final class ScriptProcessor {

    /** What is shown for one version of the text. */
    record ProcessedScript(List<StyledSpan> highlighting, ParserResult parsed, ScriptOptions options) {

        /** The preview page; made only when asked for, because the preview is not updated on every key. */
        String previewHtml() {
            return PreviewDocument.html(parsed, options);
        }
    }

    private final ScriptHighlighter highlighter = new ScriptHighlighter();

    /** Parsed with the options of the script (spec, 4.17): they decide how the characters are sorted. */
    ProcessedScript process(String text) {
        ScriptOptions options = ScriptOptions.of(text);
        Parser parser = FountainParserFactory.create(PreviewDocument.previewOptions(options));
        ParserResult parsed = parser.parse(text);
        return new ProcessedScript(highlighter.highlight(text, parsed.content()), parsed, options);
    }
}
