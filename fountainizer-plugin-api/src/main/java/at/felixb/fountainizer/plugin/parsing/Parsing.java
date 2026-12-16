package at.felixb.fountainizer.plugin.parsing;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.component.Color;

import java.util.Map;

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
     * Adds {@code extension} to the parser of the editor; its types of lines have the color of action in the editor.
     * See {@link #addExtension(ParserExtension, Map)}.
     */
    default Registration addExtension(ParserExtension extension) {
        return addExtension(extension, Map.of());
    }

    /**
     * Adds {@code extension} to the parser of the editor, until the registration is closed or the plugin stops. The
     * editor shows the lines of its types in {@code colors} and lays them out as they are printed; it shows the text
     * of its markup, marks included, with the emphasis it is printed with and in {@code colors}.
     * <p>
     * Its id is the id of the plugin, or starts with the id of the plugin and a dot, so that the ids of its types
     * show which plugin they belong to.
     *
     * @param colors the colors of the extension's types of lines and of its markup in the editor, by their ids; a
     *               type that is not in it has the color of action, a markup that is not in it the color of its line
     *               (hidden markup that of notes). Colors of the palette, such as {@link Color#TRANSITION}, change
     *               with the palette and fit the light and the dark ones alike.
     * @throws IllegalArgumentException if the id does not start with the id of the plugin, an extension with the same
     *                                  id is added already, or a key of {@code colors} is neither the id of one of the
     *                                  extension's types nor of one of its markups
     */
    Registration addExtension(ParserExtension extension, Map<String, Color> colors);

    /**
     * Adds {@code marker}, which draws notes into the text of every open script, until the registration is closed or
     * the plugin stops. It runs after each time a script is parsed; see {@link Marker}. Its marks lie over the
     * highlighting, and the places the search finds lie over them.
     * <p>
     * If it throws or gives a mark that goes beyond the end of the text, the editor switches it off until it starts
     * again, takes away its marks and tells the user.
     */
    Registration addMarker(Marker marker);

    /**
     * Starts building a parser extension with {@code id}, to be added with {@link #addExtension}; see
     * {@link ExtensionBuilder}.
     */
    ExtensionBuilder extension(String id);

    /**
     * Starts building a type of line with {@code id} and {@code name} for a parser extension; see
     * {@link LineTypeBuilder}.
     *
     * @param id   the id of the extension, a dot and a name, such as {@code at.example.radio.sound}; lower-case
     *             letters, digits, dots and hyphens
     * @param name what the user sees, such as in the settings and in the search for elements
     */
    LineTypeBuilder lineType(String id, String name);

    /**
     * {@code text} parsed as the editor parses it, with every active parser extension. What the result depends on
     * besides the text, such as the order of the characters, the script names in the block at its end.
     */
    ParserResult parse(String text);

    /** {@code text} parsed as {@link #parse(String)}; {@code options} do not change the result. */
    ParserResult parse(String text, Options options);
}
