package at.hsol.fountainizer.plugin.parsing;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.parser.extension.ParserExtension;
import at.hsol.fountainizer.plugin.Registration;

/**
 * The editor's parser: parsing text, and adding to the Fountain syntax.
 * <p>
 * A parser extension that a plugin adds is used everywhere the editor parses: for the highlighting and the script
 * details, the preview, printing and exporting. When one is added or taken away, the open scripts are parsed again.
 * If an extension throws while parsing, the editor switches it off until it starts again, tells the user, and parses
 * without it.
 * <p>
 * All methods may be called on any thread. Parsing a long script takes a moment, so a plugin that parses often does
 * it on {@code context.background()}.
 */
public interface Parsing {

    /**
     * Adds {@code extension} to the parser of the editor, until the registration is closed or the plugin stops.
     * <p>
     * Its id is the id of the plugin, or starts with the id of the plugin and a dot, so that the ids of its types
     * show which plugin they belong to.
     *
     * @throws IllegalArgumentException if the id does not start with the id of the plugin, or an extension with the
     *                                  same id is added already
     */
    Registration addExtension(ParserExtension extension);

    /** {@code text} parsed with the editor's options and every active parser extension. */
    ParserResult parse(String text);

    /** {@code text} parsed with {@code options} and every active parser extension. */
    ParserResult parse(String text, Options options);
}
