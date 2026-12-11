package at.hsol.fountainizer.ui.editorui.script;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.parser.FountainParserFactory;

/**
 * The one place the editor gets its parser from: for highlighting and the details, the preview, printing and
 * exporting, and the dialog of unsaved scripts. Everything else in the editor sees only what the parser gives, through
 * the interfaces of the API ({@code ParserResult}, {@code Content}, {@code Line} and so on).
 * <p>
 * Another parser could be used by changing only this class, as long as it fills those interfaces the way the Fountain
 * parser does: for instance, the editor relies on {@code Line.getLineNr()} being the line of the text the line came
 * from, as the highlighting is put on the text by it.
 */
public final class Parsers {

    private Parsers() {
    }

    /** A parser that reads Fountain with {@code options}. */
    public static Parser create(Options options) {
        return FountainParserFactory.create(options);
    }
}
