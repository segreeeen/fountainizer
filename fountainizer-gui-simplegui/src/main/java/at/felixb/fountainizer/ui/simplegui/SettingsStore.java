package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import java.util.prefs.BackingStoreException;
import java.util.prefs.Preferences;

/** Remembers the settings and the last used folder between launches (java.util.prefs, per user). */
final class SettingsStore {
    private static final System.Logger LOG = System.getLogger(SettingsStore.class.getName());

    /**
     * Where the settings are kept. The path is fixed rather than taken from the package, which was named differently
     * before: so users keep the settings they made with earlier versions.
     */
    private static final String NODE_PATH = "/at/hsol/fountainizer/ui/simplegui";

    private final Preferences node;

    SettingsStore(Preferences node) {
        this.node = node;
    }

    static SettingsStore forCurrentUser() {
        return new SettingsStore(Preferences.userRoot().node(NODE_PATH));
    }

    GuiSettings load() {
        GuiSettings d = GuiSettings.defaults();
        return new GuiSettings(
                node.getBoolean("pdf", d.pdf()),
                node.getBoolean("html", d.html()),
                node.getBoolean("titlePage", d.titlePage()),
                node.getBoolean("characterPage", d.characterPage()),
                sortMode(node.get("sort", d.sort().name())),
                node.getBoolean("takeNumbers", d.takeNumbers()),
                node.getBoolean("pageNumbers", d.pageNumbers()),
                // the highlighted character belongs to one script, so it is not kept
                d.highlight(),
                d.highlightCharacter());
    }

    void save(GuiSettings s) {
        node.putBoolean("pdf", s.pdf());
        node.putBoolean("html", s.html());
        node.putBoolean("titlePage", s.titlePage());
        node.putBoolean("characterPage", s.characterPage());
        node.put("sort", s.sort().name());
        node.putBoolean("takeNumbers", s.takeNumbers());
        node.putBoolean("pageNumbers", s.pageNumbers());
        node.remove("highlight"); // stored by earlier versions
        node.remove("highlightCharacter");
        flush();
    }

    /** The folder of the last opened script, if it still exists. */
    Optional<Path> lastDirectory() {
        String dir = node.get("lastDirectory", null);
        return Optional.ofNullable(dir).map(Path::of).filter(Files::isDirectory);
    }

    void setLastDirectory(Path dir) {
        node.put("lastDirectory", dir.toAbsolutePath().toString());
        flush();
    }

    private static Options.SortMode sortMode(String name) {
        try {
            return Options.SortMode.valueOf(name);
        } catch (IllegalArgumentException e) {
            return Options.SortMode.BY_NAME;
        }
    }

    private void flush() {
        try {
            node.flush();
        } catch (BackingStoreException e) {
            // not fatal: the settings are just not remembered
            LOG.log(System.Logger.Level.WARNING, "Could not save settings", e);
        }
    }
}
