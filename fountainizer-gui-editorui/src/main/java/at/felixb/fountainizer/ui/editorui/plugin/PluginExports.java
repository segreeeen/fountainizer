package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.export.ExportFormat;
import at.felixb.fountainizer.plugin.export.Exports;
import at.felixb.fountainizer.ui.editorui.print.PluginFormat;
import at.felixb.fountainizer.ui.editorui.print.PluginFormats;

import java.util.Objects;
import java.util.function.Function;

/**
 * The export formats of one plugin. They go into the editor's formats at once, so that a taken id is told to the
 * plugin by an exception; they are held with the plugin's other parts and go with them.
 */
final class PluginExports implements Exports {

    private final String pluginId;
    private final String pluginName;
    private final PluginFormats formats;
    private final Function<at.felixb.fountainizer.ui.editorui.extension.Registration, Registration> hold;

    /**
     * @param formats the editor's export formats of plugins
     * @param hold    keeps a format that is added with the plugin's other parts, and gives the plugin what takes it
     *                away
     */
    PluginExports(String pluginId, String pluginName, PluginFormats formats,
                  Function<at.felixb.fountainizer.ui.editorui.extension.Registration, Registration> hold) {
        this.pluginId = pluginId;
        this.pluginName = pluginName;
        this.formats = formats;
        this.hold = hold;
    }

    @Override
    public Registration register(ExportFormat format) {
        Objects.requireNonNull(format);
        try {
            return hold.apply(formats.add(new PluginFormat(pluginId + "/" + format.id(), format.name(),
                    format.extension(), pluginName, format.writer()::write)));
        } catch (IllegalArgumentException e) {
            throw new IllegalArgumentException("The plugin has an export format with the id " + format.id()
                    + " already", e);
        }
    }
}
