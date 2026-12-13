package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.export.ExportFormat;
import at.felixb.fountainizer.ui.editorui.print.PluginFormat;
import at.felixb.fountainizer.ui.editorui.print.PluginFormats;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The export formats of a plugin go into the editor's under the plugin's id. */
class PluginExportsTest {

    private final PluginFormats formats = new PluginFormats();
    private final PluginExports exports = new PluginExports("radio", "Radio", formats, added -> added::close);

    @Test
    void aFormatIsOfferedUntilItIsTakenAway() throws Exception {
        Registration added = exports.register(ExportFormat.of("scenes", "Szenen", "csv",
                (parsed, options) -> new byte[] {42}));
        PluginFormat format = formats.all().getFirst();
        assertEquals(List.of("radio/scenes", "Szenen", "csv", "Radio"),
                List.of(format.key(), format.name(), format.extension(), format.pluginName()));
        assertEquals(42, format.writer().write(null, null)[0]);

        assertThrows(IllegalArgumentException.class, () -> exports.register(ExportFormat.of("scenes", "Noch einmal",
                "txt", (parsed, options) -> new byte[0])));
        added.close();
        assertEquals(List.of(), formats.all());
    }
}
