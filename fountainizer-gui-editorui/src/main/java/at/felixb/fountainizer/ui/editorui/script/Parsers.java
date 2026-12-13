package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Parser;

/**
 * The one place the editor gets its parser from: for highlighting and the details, the preview, printing and
 * exporting, and the dialog of unsaved scripts. Each parser uses the parser extensions of the plugins
 * ({@link ParserExtensions}). Everything else in the editor sees only what the parser gives, through the interfaces of
 * the API ({@code ParserResult}, {@code Content}, {@code Line} and so on).
 * <p>
 * Another parser could be used by changing only this class and {@link ParserExtensions#parse}, as long as it fills
 * those interfaces the way the Fountain parser does: for instance, the editor relies on {@code Line.getLineNr()}
 * being the line of the text the line came from, as the highlighting is put on the text by it.
 */
public final class Parsers {

    private Parsers() {
    }

    /**
     * A parser that reads Fountain with {@code options} and the parser extensions active in the editor. It takes the
     * extensions that are active when it parses, so a parser kept for long also uses those added later.
     */
    public static Parser create(Options options) {
        return text -> ParserExtensions.shared().parse(options, text);
    }
}
