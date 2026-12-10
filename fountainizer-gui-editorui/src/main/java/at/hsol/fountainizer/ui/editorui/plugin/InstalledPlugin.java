package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.PluginInfo;

import java.nio.file.Path;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * A plugin in the plugins folder, as the management shows it (plugin spec, 4.3).
 *
 * @param folder  where it is installed
 * @param info    what it says about itself; empty if its JAR cannot be read
 * @param status  how it is since the start of the editor
 * @param detail  why it is not loaded or failed; empty otherwise
 * @param on      whether it is switched on for the next start
 * @param granted the permissions the user granted it
 * @param change  what the user changed since the start; it takes effect with the next start
 */
public record InstalledPlugin(Path folder, Optional<PluginInfo> info, Status status, String detail, boolean on,
                              Set<String> granted, Optional<Change> change) {

    /** How a plugin is since the start of the editor. */
    public enum Status {
        /** Loaded and started. */
        ACTIVE,
        /** Switched off by the user. */
        OFF,
        /** Not loaded: not a plugin this editor can load (spec, 5.1, 5.3). */
        INCOMPATIBLE,
        /** Loaded, but it failed in its start (5.4). */
        FAILED,
        /** Installed after the start. */
        NEW
    }

    /** What the user changed since the start. */
    public enum Change {
        INSTALLED, UPDATED, SWITCHED_ON, SWITCHED_OFF
    }

    /** Its name, or the name of its folder if its JAR cannot be read. */
    public String name() {
        return info.map(PluginInfo::name).orElse(folder.getFileName().toString());
    }

    /** The permissions it asks for that the user did not grant it (spec, 4.4). */
    public Set<String> notGranted() {
        return info.map(plugin -> plugin.permissions().stream().filter(permission -> !granted.contains(permission))
                .collect(Collectors.toCollection(TreeSet::new))).<Set<String>>map(set -> set).orElse(Set.of());
    }
}
