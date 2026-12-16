package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.dialect.Session;

/**
 * The dialect of every script the editor reads: Fountain as Fountainizer writes it. Every parser the editor builds
 * reads with it ({@code script/Parsers}), so highlighting, preview, export and plugins all see the same meaning. What
 * it adds to Fountain is described at {@link FountainizerSession}.
 */
public final class FountainizerDialect implements Dialect {

    /** The one dialect; it holds nothing, so all parsers share it. */
    public static final FountainizerDialect INSTANCE = new FountainizerDialect();

    private FountainizerDialect() {
    }

    @Override
    public Session start(String text) {
        return new FountainizerSession(text);
    }
}
