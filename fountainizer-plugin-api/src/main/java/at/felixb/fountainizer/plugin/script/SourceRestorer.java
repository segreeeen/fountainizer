package at.felixb.fountainizer.plugin.script;

import java.util.Optional;

/**
 * Opens the scripts of a plugin's sources again when the editor restores the last session; added with
 * {@link Scripts#restoreWith}.
 */
@FunctionalInterface
public interface SourceRestorer {

    /**
     * The source with this {@link DocumentSource#key()}, if the plugin can open it again, such as by joining the shared
     * session once more. Called on the plugin's thread. Without one, the script stays open with the text of its last
     * backup, as a script that was never saved.
     */
    Optional<DocumentSource> reopen(String key);
}
