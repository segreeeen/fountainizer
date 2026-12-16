package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Parser;
import at.felixb.fountainizer.core.api.parser.dialect.Dialect;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;

import java.util.List;
import java.util.Objects;

public class FountainParserFactory {

    /** A parser for Fountain as it is, without extensions and without a dialect. */
    public static Parser create(Options options) {
        return create(options, List.of());
    }

    /**
     * A parser for Fountain with {@code extensions}, without a dialect; they run in the order of their ids,
     * whatever the order of the list. Without extensions, it parses exactly as {@link #create(Options)}.
     *
     * @throws IllegalArgumentException if two extensions have the same id
     */
    public static Parser create(Options options, List<ParserExtension> extensions) {
        return new FountainParser(options, null, extensions);
    }

    /**
     * A parser for Fountain in {@code dialect}, with {@code extensions}; the extensions run in the order of their
     * ids, whatever the order of the list.
     *
     * @throws IllegalArgumentException if two extensions have the same id
     */
    public static Parser create(Options options, Dialect dialect, List<ParserExtension> extensions) {
        return new FountainParser(options, Objects.requireNonNull(dialect), extensions);
    }
}
