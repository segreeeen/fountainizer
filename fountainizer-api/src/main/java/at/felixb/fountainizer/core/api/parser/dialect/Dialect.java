package at.felixb.fountainizer.core.api.parser.dialect;

/**
 * A dialect of Fountain. It must not change once built, so that one dialect can serve several parses at the same
 * time, on any thread; what it learns while reading a script belongs to the {@link Session} of that parse.
 */
public interface Dialect {

    /**
     * A new session for one parse.
     *
     * @param text the whole script as it is written, before the parser changes anything
     */
    Session start(String text);
}
