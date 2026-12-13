package at.felixb.fountainizer.ui.editorui.backup;

import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.script.ScriptSource;

import java.io.IOException;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.InvalidPathException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

/**
 * What was open when the editor was closed: the windows with position and size, and their tabs in
 * order. A tab is found again by its backups, which hold its last text, and its file. Kept in
 * {@code ~/.fountainizer/session.properties}:
 * <pre>
 * windows=1
 * window.0.x=100.0          position and size; maximized=true/false
 * window.0.selected=1       the tab in front
 * window.0.tabs=2
 * window.0.tab.0.backup=f-…  key of its backups ({@link BackupStore})
 * window.0.tab.0.file=/home/me/script.fountain   missing for a script that was never saved
 * window.0.tab.0.source.plugin=at.example.share   for a script of a plugin's source: the plugin
 * window.0.tab.0.source.key=room-42                 and the key of the source
 * window.0.pane.preview.side=right   where the panes are ({@link DockLayout#write})
 * </pre>
 *
 * @param windows the windows, the first one first
 */
public record Session(List<Window> windows) {

    private static final System.Logger LOG = System.getLogger(Session.class.getName());

    /**
     * @param selected the tab in front, counted from 0
     * @param layout   where the panes are
     */
    public record Window(double x, double y, double width, double height, boolean maximized, int selected,
                         List<Tab> tabs, DockLayout layout) {
    }

    /**
     * @param backupKey where its backups are
     * @param file      its file, null for a script that was never saved
     * @param source    the source of a plugin it comes from, null for others
     */
    public record Tab(String backupKey, Path file, ScriptSource.Reference source) {

        /** A tab that comes from no source of a plugin. */
        public Tab(String backupKey, Path file) {
            this(backupKey, file, null);
        }
    }

    public Session {
        windows = List.copyOf(windows);
    }

    public int tabCount() {
        return windows.stream().mapToInt(window -> window.tabs().size()).sum();
    }

    /** The session in {@code file}; none if there is none or it cannot be read. */
    public static Optional<Session> load(Path file) {
        if (!Files.exists(file)) {
            return Optional.empty();
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
            return Optional.of(read(properties));
        } catch (IOException | RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The last session could not be read from " + file, e);
            return Optional.empty();
        }
    }

    /** Writes the session to {@code file}, replacing it as a whole: a crash never leaves half a session. */
    public void save(Path file) {
        Properties properties = new Properties();
        properties.setProperty("windows", Integer.toString(windows.size()));
        for (int w = 0; w < windows.size(); w++) { // the number is part of the key
            Window window = windows.get(w);
            String prefix = "window." + w + ".";
            properties.setProperty(prefix + "x", Double.toString(window.x()));
            properties.setProperty(prefix + "y", Double.toString(window.y()));
            properties.setProperty(prefix + "width", Double.toString(window.width()));
            properties.setProperty(prefix + "height", Double.toString(window.height()));
            properties.setProperty(prefix + "maximized", Boolean.toString(window.maximized()));
            properties.setProperty(prefix + "selected", Integer.toString(window.selected()));
            properties.setProperty(prefix + "tabs", Integer.toString(window.tabs().size()));
            for (int t = 0; t < window.tabs().size(); t++) { // the number is part of the key
                Tab tab = window.tabs().get(t);
                properties.setProperty(prefix + "tab." + t + ".backup", tab.backupKey());
                if (tab.source() != null) {
                    properties.setProperty(prefix + "tab." + t + ".source.plugin", tab.source().pluginId());
                    properties.setProperty(prefix + "tab." + t + ".source.key", tab.source().key());
                }
                if (tab.file() != null) {
                    properties.setProperty(prefix + "tab." + t + ".file", tab.file().toString());
                }
            }
            window.layout().write(properties, prefix);
        }
        try {
            Files.createDirectories(file.getParent());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                properties.store(writer, "Fountainizer editor: the last session");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static Session read(Properties properties) {
        List<Window> windows = new ArrayList<>();
        Set<String> seen = new HashSet<>(); // a script is open once; a session with it twice keeps the first
        for (int w = 0; w < number(properties, "windows"); w++) { // the number is part of the key
            String prefix = "window." + w + ".";
            List<Tab> tabs = new ArrayList<>();
            for (int t = 0; t < number(properties, prefix + "tabs"); t++) { // the number is part of the key
                tab(properties, prefix + "tab." + t + ".")
                        .filter(tab -> seen.add(tab.backupKey()))
                        .ifPresent(tabs::add);
            }
            if (!tabs.isEmpty()) {
                windows.add(new Window(
                        decimal(properties, prefix + "x"), decimal(properties, prefix + "y"),
                        decimal(properties, prefix + "width"), decimal(properties, prefix + "height"),
                        Boolean.parseBoolean(properties.getProperty(prefix + "maximized")),
                        Math.clamp(number(properties, prefix + "selected"), 0, tabs.size() - 1),
                        tabs, DockLayout.read(properties, prefix)));
            }
        }
        return new Session(windows);
    }

    /** A tab whose backup key is not one of ours is left out: the key becomes a folder name. */
    private static Optional<Tab> tab(Properties properties, String prefix) {
        String key = properties.getProperty(prefix + "backup", "");
        if (!BackupStore.isKey(key)) {
            LOG.log(System.Logger.Level.WARNING, "Not a backup key, the tab is left out: " + key);
            return Optional.empty();
        }
        String file = properties.getProperty(prefix + "file");
        String sourcePlugin = properties.getProperty(prefix + "source.plugin");
        String sourceKey = properties.getProperty(prefix + "source.key");
        ScriptSource.Reference source = sourcePlugin != null && sourceKey != null
                ? new ScriptSource.Reference(sourcePlugin, sourceKey) : null;
        try {
            return Optional.of(new Tab(key, file == null ? null : Path.of(file), source));
        } catch (InvalidPathException e) {
            LOG.log(System.Logger.Level.WARNING, "Not a file, the tab is left out: " + file, e);
            return Optional.empty();
        }
    }

    private static int number(Properties properties, String key) {
        return Integer.parseInt(properties.getProperty(key, "0").strip());
    }

    private static double decimal(Properties properties, String key) {
        return Double.parseDouble(properties.getProperty(key, "0").strip());
    }
}
