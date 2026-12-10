package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.settings.EditorHome;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import at.hsol.fountainizer.ui.editorui.window.EditorWindow;
import at.hsol.fountainizer.ui.editorui.window.Extensions;
import at.hsol.fountainizer.ui.editorui.window.Notices;
import javafx.application.Platform;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Properties;
import java.util.Set;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * The plugins of the editor (plugin spec, 5, 6): loads them at the start, each on a thread of its own, tells them what
 * the editor does (windows, scripts, the window in front) and stops them when the editor closes.
 * <p>
 * Whether a plugin is switched on, and which permissions the user granted it, is kept in the settings file under
 * {@code plugins.<id>.enabled} and {@code plugins.<id>.permissions}; the plugin's own settings are under
 * {@code plugin.<id>.}. A plugin is on unless it is switched off.
 */
public final class PluginHost {

    private static final System.Logger LOG = System.getLogger(PluginHost.class.getName());
    /** How long the editor waits for each plugin to stop when it closes. */
    private static final long STOP_MILLIS = 1000;

    private final Extensions extensions;
    private final Executor settingsSaver;
    private final Path settingsFile = EditorHome.settings();
    private final EditorSources sources = new EditorSources();
    /** For the background work of all plugins: a thread for each piece of work. */
    private final ExecutorService background = Executors.newVirtualThreadPerTaskExecutor();
    private final List<RunningPlugin> running = new ArrayList<>();
    private Properties savedSettings = new Properties();

    /**
     * @param extensions    where the plugins add their parts
     * @param settingsSaver the thread that saves the editor's settings
     */
    public PluginHost(Extensions extensions, Executor settingsSaver) {
        this.extensions = extensions;
        this.settingsSaver = settingsSaver;
    }

    /** Loads the plugins and starts them. Call once on the JavaFX thread, when the first window is shown. */
    public void start() {
        try {
            savedSettings = SettingsFile.read(settingsFile);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The settings could not be read for the plugins", e);
        }
        ModuleLayer layer = PluginHost.class.getModule().getLayer();
        PluginLoader loader = new PluginLoader(layer != null ? layer : ModuleLayer.boot());
        for (PluginLoader.Result result : loader.loadAll(EditorHome.plugins(), this::isEnabled, this::granted)) {
            switch (result) {
                case PluginLoader.Loaded loaded -> running.add(new RunningPlugin(loaded, this));
                case PluginLoader.Rejected rejected -> showNotice(Notices.Level.ERROR,
                        Messages.get(MessageKey.PLUGIN_NOT_LOADED, rejected.name(), rejected.reason()));
            }
        }
        running.forEach(RunningPlugin::start);
    }

    /** Stops the plugins; the editor is closing. */
    public void stop() {
        running.forEach(plugin -> plugin.stop(STOP_MILLIS));
        background.shutdownNow();
    }

    private boolean isEnabled(String id) {
        return !"false".equals(savedSettings.getProperty("plugins." + id + ".enabled", "").strip());
    }

    private Set<String> granted(String id) {
        return Arrays.stream(savedSettings.getProperty("plugins." + id + ".permissions", "").split(","))
                .map(String::strip).filter(permission -> !permission.isEmpty()).collect(Collectors.toSet());
    }

    // ---- What the editor does, on the JavaFX thread ----

    public void windowAdded(EditorWindow window) {
        sources.windowAdded(window);
    }

    public void windowClosed(EditorWindow window) {
        sources.windowClosed(window);
    }

    /** {@code window} came to the front. */
    public void frontChanged(EditorWindow window) {
        sources.frontChanged(window);
    }

    public void documentAdded(ScriptDocument document) {
        sources.documentAdded(document);
    }

    public void documentClosed(ScriptDocument document) {
        sources.documentClosed(document);
    }

    // ---- For the plugins ----

    /** Shows a notice in the window in front. Call from any thread. */
    void showNotice(Notices.Level level, String text) {
        Platform.runLater(() -> sources.frontWindow().ifPresent(window -> window.showNotice(level, text)));
    }

    EditorSources sources() {
        return sources;
    }

    Extensions extensions() {
        return extensions;
    }

    Executor background() {
        return background;
    }

    Properties savedSettings() {
        return savedSettings;
    }

    Path settingsFile() {
        return settingsFile;
    }

    Executor settingsSaver() {
        return settingsSaver;
    }
}
