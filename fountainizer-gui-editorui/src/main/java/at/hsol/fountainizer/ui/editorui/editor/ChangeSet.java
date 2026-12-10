package at.hsol.fountainizer.ui.editorui.editor;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The changes of the text in one step (plugin spec, 8.3), such as a key typed, a replace all or an undo. They are
 * made one after the other, in this order; the position of each is in the text as the ones before left it.
 *
 * @param version  the version of the text after the step; each step counts one up
 * @param changes  at least one
 * @param origin   where they came from
 * @param pluginId the plugin, for {@link ChangeOrigin#PLUGIN} and {@link ChangeOrigin#REMOTE}; else empty
 */
public record ChangeSet(long version, List<TextChange> changes, ChangeOrigin origin, Optional<String> pluginId) {

    public ChangeSet {
        changes = List.copyOf(changes);
        if (changes.isEmpty()) {
            throw new IllegalArgumentException("A step without changes");
        }
        Objects.requireNonNull(origin);
        Objects.requireNonNull(pluginId);
    }
}
