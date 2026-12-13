package at.felixb.fountainizer.plugin.parsing;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.script.Mark;

import java.util.List;

/**
 * Draws notes into the text of every open script, such as a wavy line under speeches that are too long; added with
 * {@link Parsing#addMarker}.
 * <p>
 * It runs on the plugin's thread after each time a script is parsed, with the text and the result of that parse.
 * Its marks replace the ones it gave for that script before. If the text has changed since, the editor moves the
 * marks with the changes, so they stay on the same words.
 */
@FunctionalInterface
public interface Marker {

    /**
     * The marks for {@code text}, with positions in it.
     *
     * @param text   the text of the script, as it was parsed
     * @param parsed the result of parsing it
     */
    List<Mark> marks(String text, ParserResult parsed);
}
