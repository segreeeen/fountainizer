package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.ParserResult;

import java.io.IOException;
import java.util.Objects;

/**
 * A format of a plugin in the export dialog, besides PDF and HTML.
 *
 * @param key        the plugin's id, a slash and the format's id: what the export settings remember
 * @param name       the label of its check box
 * @param extension  the extension of its file, without the dot
 * @param pluginName the name of the plugin, for the tooltip and for errors
 * @param writer     makes the content of the file
 */
public record PluginFormat(String key, String name, String extension, String pluginName, Writer writer) {

    /** Makes the content of the file of a format. */
    @FunctionalInterface
    public interface Writer {
        byte[] write(ParserResult parsed, Options options) throws IOException;
    }

    public PluginFormat {
        Objects.requireNonNull(key);
        Objects.requireNonNull(name);
        Objects.requireNonNull(extension);
        Objects.requireNonNull(pluginName);
        Objects.requireNonNull(writer);
    }
}
