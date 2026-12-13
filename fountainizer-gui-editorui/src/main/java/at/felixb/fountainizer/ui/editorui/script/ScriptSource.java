package at.felixb.fountainizer.ui.editorui.script;

import javafx.scene.Node;

import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Function;

/**
 * Where a script comes from that is not a file: a source of a plugin.
 *
 * @param pluginId the plugin the source belongs to
 * @param key      tells the source apart from the plugin's others, also after the editor starts again
 * @param title    the title in the tab
 * @param mark     what the tab shows before the title, if anything; made on the JavaFX thread
 * @param tooltip  what the tab shows when the mouse rests on it, if anything
 * @param save     saves a text at the source; the answer comes on any thread
 */
public record ScriptSource(String pluginId, String key, String title, Optional<Node> mark, Optional<String> tooltip,
                           Function<String, CompletableFuture<SaveResult>> save) {

    /** What the source did when the script was saved. */
    public enum SaveResult {
        /** The source has the text now. */
        SAVED,
        /** The source does not save it: the editor asks for a file and writes a copy there. */
        SAVE_AS
    }

    public ScriptSource {
        Objects.requireNonNull(pluginId);
        Objects.requireNonNull(key);
        Objects.requireNonNull(title);
        Objects.requireNonNull(mark);
        Objects.requireNonNull(tooltip);
        Objects.requireNonNull(save);
    }

    /** What the session remembers of it. */
    public Reference reference() {
        return new Reference(pluginId, key);
    }

    /** A source by the plugin it belongs to and its key, as the session remembers it. */
    public record Reference(String pluginId, String key) {

        public Reference {
            Objects.requireNonNull(pluginId);
            Objects.requireNonNull(key);
        }
    }
}
