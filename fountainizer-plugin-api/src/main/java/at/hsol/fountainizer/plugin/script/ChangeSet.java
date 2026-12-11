package at.hsol.fountainizer.plugin.script;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * The changes of the text in one step (spec 8.3), such as a key typed, a replace all or an undo. They were made one
 * after the other, in this order: the position of each is in the text as the ones before left it.
 *
 * @param version  the version of the text after the step
 * @param changes  at least one
 * @param origin   where they came from
 * @param pluginId the plugin that made them, for {@link ChangeOrigin#PLUGIN}, {@link ChangeOrigin#REMOTE} and a
 *                 {@link ChangeOrigin#LOAD} by a plugin; else empty
 */
public record ChangeSet(long version, List<Change> changes, ChangeOrigin origin, Optional<String> pluginId) {

    public ChangeSet {
        changes = List.copyOf(changes);
        Objects.requireNonNull(origin);
        Objects.requireNonNull(pluginId);
    }
}
