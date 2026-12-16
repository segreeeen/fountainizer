package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.parser.extension.ParserExtensionException;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.parsing.ExtensionBuilder;
import at.felixb.fountainizer.plugin.parsing.LineTypeBuilder;
import at.felixb.fountainizer.plugin.parsing.Marker;
import at.felixb.fountainizer.plugin.parsing.Parsing;
import at.felixb.fountainizer.ui.editorui.preview.PreviewDocument;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;

import java.util.HashMap;
import java.util.Map;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The editor's parser as one plugin sees it. Its parser extensions go into the editor's set at once, so that a wrong
 * or taken id is told to the plugin by an exception; they are held with the plugin's other parts and go with them.
 */
final class PluginParsing implements Parsing {

    private final String pluginId;
    private final ParserExtensions extensions;
    private final PluginMarkers markers;
    private final Function<at.felixb.fountainizer.ui.editorui.extension.Registration, Registration> hold;
    private final Consumer<ParserExtensionException> failed;

    /**
     * @param pluginId   the id of the plugin; the ids of its extensions start with it
     * @param extensions the editor's set of parser extensions
     * @param markers    the plugin's markers
     * @param hold       keeps an extension that is added with the plugin's other parts, and gives the plugin what takes
     *                   it away
     * @param failed     told when one of the plugin's extensions throws while parsing and is switched off
     */
    PluginParsing(String pluginId, ParserExtensions extensions, PluginMarkers markers,
                  Function<at.felixb.fountainizer.ui.editorui.extension.Registration, Registration> hold,
                  Consumer<ParserExtensionException> failed) {
        this.pluginId = pluginId;
        this.extensions = extensions;
        this.markers = markers;
        this.hold = hold;
        this.failed = failed;
    }

    @Override
    public Registration addExtension(ParserExtension extension, Map<String, Color> colors) {
        Objects.requireNonNull(extension);
        if (!belongsToPlugin(extension.id())) {
            throw new IllegalArgumentException("The id of a parser extension has to be the id of the plugin, "
                    + pluginId + ", or start with it and a dot: " + extension.id());
        }
        Map<String, String> css = new HashMap<>();
        colors.forEach((id, color) -> css.put(Objects.requireNonNull(id),
                PluginScript.css(Objects.requireNonNull(color))));
        return hold.apply(extensions.add(pluginId, extension, css, failed));
    }

    @Override
    public Registration addMarker(Marker marker) {
        return hold.apply(markers.add(Objects.requireNonNull(marker)));
    }

    private boolean belongsToPlugin(String id) {
        return id.equals(pluginId) || id.startsWith(pluginId + ".");
    }

    @Override
    public ExtensionBuilder extension(String id) {
        return new PluginExtensionBuilder(Objects.requireNonNull(id));
    }

    @Override
    public LineTypeBuilder lineType(String id, String name) {
        return new PluginLineTypeBuilder(Objects.requireNonNull(id), Objects.requireNonNull(name));
    }

    /** Parsed with the options the text names in the block at its end ({@link ScriptOptions#of(String)}). */
    @Override
    public ParserResult parse(String text) {
        return parse(text, PreviewDocument.previewOptions(ScriptOptions.of(text)));
    }

    @Override
    public ParserResult parse(String text, Options options) {
        return extensions.parse(Objects.requireNonNull(options), Objects.requireNonNull(text));
    }
}
