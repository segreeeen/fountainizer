package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Parser;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;

import java.util.List;

public class FountainParserFactory {

    /** A parser for Fountain as it is, without extensions. */
    public static Parser create(Options options) {
        return create(options, List.of());
    }

    /**
     * A parser for Fountain with {@code extensions} (plugin spec, 13.1); they run in the order of their ids, whatever
     * the order of the list. Without extensions, it parses exactly as {@link #create(Options)}.
     *
     * @throws IllegalArgumentException if two extensions have the same id
     */
    public static Parser create(Options options, List<ParserExtension> extensions) {
        return new FountainParser(options, extensions);
    }
}
