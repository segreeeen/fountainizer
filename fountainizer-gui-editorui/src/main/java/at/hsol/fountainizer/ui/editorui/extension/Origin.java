package at.hsol.fountainizer.ui.editorui.extension;

import java.util.Objects;

/**
 * Who added an entry to an extendable place: the editor itself or a plugin. In every place the entries of one origin
 * stay together in a block of their own (plugin spec, 7.2).
 *
 * @param id {@code editor}, or {@code plugin.} followed by the id of the plugin
 */
public record Origin(String id) {

    /** The editor's own entries. */
    public static final Origin EDITOR = new Origin("editor");

    public Origin {
        Objects.requireNonNull(id);
    }

    /** The entries of the plugin with this id. */
    public static Origin plugin(String pluginId) {
        return new Origin("plugin." + pluginId);
    }

    public boolean isEditor() {
        return equals(EDITOR);
    }
}
