package at.hsol.fountainizer.core.api.parser.extension;

import at.hsol.fountainizer.core.api.parser.ParserResult;

/**
 * Works on the finished result of the parser (plugin spec, 9.5 and 13.5), such as to add data or to give lines
 * another meaning. It runs after everything else the parser does, the rules, title page and markup of all extensions
 * included; processors of several extensions run in the order of their ids.
 * <p>
 * It may change the result only through the few changes of {@code editor}. Like a rule, it must give the same result
 * for the same text: the parser runs it in the background, and may run it again at any time.
 */
@FunctionalInterface
public interface ResultProcessor {

    /**
     * Works on {@code result}, changing it through {@code editor}; what it throws, or a change the editor refuses,
     * makes parsing fail with a {@link ParserExtensionException} that names its extension.
     */
    void process(ParserResult result, ResultEditor editor);
}
