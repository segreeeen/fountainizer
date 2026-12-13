package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.PluginInfo;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.script.PluginPresence;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.script.ScriptSource;
import at.felixb.fountainizer.ui.editorui.settings.EditorHome;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;
import at.felixb.fountainizer.ui.editorui.window.EditorWindow;
import at.felixb.fountainizer.ui.editorui.window.Extensions;
import at.felixb.fountainizer.ui.editorui.window.Notices;
import javafx.application.Platform;
import javafx.beans.property.ReadOnlyBooleanProperty;
import javafx.beans.property.ReadOnlyBooleanWrapper;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executor;
import java.util.concurrent.Executors;
import java.util.stream.Collectors;

/**
 * The plugins of the editor: loads them at the start, each on a thread of its own, tells them
 * what the editor does (windows, scripts, the window in front) and stops them when the editor closes. The management
 * installs, switches and removes them here; that takes effect with the next start.
 * <p>
 * Whether a plugin is switched on, and which permissions the user granted it, is kept in the settings file under
 * {@code plugins.<id>.enabled} and {@code plugins.<id>.permissions}; the plugin's own settings are under
 * {@code plugin.<id>.}, its shortcuts under {@code shortcut.plugin.<id>.}. A plugin is on unless it is switched off.
 */
public final class PluginHost {

    private static final System.Logger LOG = System.getLogger(PluginHost.class.getName());
    /**
     * The system property with the folder of a plugin under development, laid out like an installed one: started
     * with the editor in addition to those installed, always on, with the permissions it asks for.
     * {@code runFountainizer} of the Gradle plugin sets it.
     */
    public static final String DEVELOPMENT_PROPERTY = "fountainizer.devPlugin";
    /** How long the JavaFX thread may be busy in code of a plugin before the plugin is named. */
    private static final java.time.Duration HANG_THRESHOLD = java.time.Duration.ofSeconds(2);
    /** How often the watchdog asks the JavaFX thread. */
    private static final java.time.Duration HANG_INTERVAL = java.time.Duration.ofMillis(250);
    /** After how long the user is asked again, after choosing to wait. */
    private static final java.time.Duration HANG_ASK_AGAIN = java.time.Duration.ofSeconds(10);
    /** How long switching off a hung plugin waits for the settings to be written. */
    private static final long SAVE_WAIT_SECONDS = 5;
    /** The end of the key of the note why a plugin that hung is off: {@code plugins.<id>.hungNotice}. */
    private static final String HUNG_NOTICE = ".hungNotice";
    /** How long the editor waits for each plugin to stop when it closes. */
    private static final long STOP_MILLIS = 1000;

    private final Extensions extensions;
    private final Executor settingsSaver;
    private final Path settingsFile;
    private final Path directory;
    private final Path dataDirectory;
    private final EditorSources sources = new EditorSources();
    /** For the background work of all plugins: a thread for each piece of work. */
    private final ExecutorService background = Executors.newVirtualThreadPerTaskExecutor();
    private final List<RunningPlugin> running = new ArrayList<>();
    /** The open scripts, in the order they were opened; on the JavaFX thread. */
    private final List<ScriptDocument> openDocuments = new ArrayList<>();
    /** How plugins open the scripts of their sources; null until the workspace gives it. */
    private SourceOpener sourceOpener;
    /** How the editor starts again after a plugin hung; null until the workspace gives it. */
    private Restarter restarter;
    /** Watches the JavaFX thread once the plugins are started; null before. */
    private FxWatchdog watchdog;
    /** The modules of the running plugins, for the watchdog's thread. */
    private volatile List<HangCulprit.PluginModules> pluginModules = List.of();
    private final PluginLoader loader;
    /** The settings as read at the start, for the plugins. */
    private Properties savedSettings = new Properties();
    /** The settings of the management as they are now: changed with each change of the user. JavaFX thread. */
    private final Properties management = new Properties();
    /** How each plugin was since the start, by its folder. JavaFX thread. */
    private final Map<Path, Started> started = new HashMap<>();
    /** What the user changed since the start, by the folder. JavaFX thread. */
    private final Map<Path, InstalledPlugin.Change> changes = new HashMap<>();
    private final ReadOnlyBooleanWrapper restartNeeded = new ReadOnlyBooleanWrapper();
    /** The folder of each installed plugin whose id is known, by the id. JavaFX thread. */
    private final Map<String, Path> folderOfId = new HashMap<>();
    /** Whether the plugins have been loaded and started; until then it is not known which are there. */
    private boolean pluginsStarted;

    /** How a plugin was at the start, and why. */
    private record Started(InstalledPlugin.Status status, String detail) {
    }

    /**
     * @param extensions    where the plugins add their parts
     * @param settingsSaver the thread that saves the editor's settings
     */
    public PluginHost(Extensions extensions, Executor settingsSaver) {
        this(extensions, settingsSaver, EditorHome.settings(), EditorHome.plugins(), EditorHome.pluginData());
    }

    PluginHost(Extensions extensions, Executor settingsSaver, Path settingsFile, Path directory, Path dataDirectory) {
        this.extensions = extensions;
        this.settingsSaver = settingsSaver;
        this.settingsFile = settingsFile;
        this.directory = directory;
        this.dataDirectory = dataDirectory;
        ModuleLayer layer = PluginHost.class.getModule().getLayer();
        this.loader = new PluginLoader(layer != null ? layer : ModuleLayer.boot());
    }

    /** The folder with the data folders of all plugins: {@code ~/.fountainizer/plugin-data}. */
    Path dataDirectory() {
        return dataDirectory;
    }

    // ---- Start and stop ----

    /** Loads the plugins and starts them. Call once on the JavaFX thread, when the first window is shown. */
    public void start() {
        try {
            savedSettings = SettingsFile.read(settingsFile);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The settings could not be read for the plugins", e);
        }
        savedSettings.stringPropertyNames().stream().filter(key -> key.startsWith("plugins."))
                .forEach(key -> management.setProperty(key, savedSettings.getProperty(key)));
        Optional<Path> development = developmentFolder();
        List<Path> folders = new ArrayList<>();
        development.ifPresent(folders::add); // first: it wins over an installed version of itself
        folders.addAll(PluginLoader.folders(directory));
        for (PluginLoader.Result result : loader.loadAll(folders,
                id -> development.isPresent() && isDevelopment(id, development.get()) || isOn(id),
                id -> development.isPresent() && isDevelopment(id, development.get())
                        ? requested(development.get()) : granted(id))) {
            switch (result) {
                case PluginLoader.Loaded loaded -> {
                    running.add(new RunningPlugin(loaded, this));
                    started.put(loaded.folder(), new Started(InstalledPlugin.Status.ACTIVE, ""));
                    folderOfId.putIfAbsent(loaded.info().id(), loaded.folder());
                }
                case PluginLoader.SwitchedOff off -> {
                    started.put(off.folder(), new Started(InstalledPlugin.Status.OFF, ""));
                    folderOfId.putIfAbsent(off.info().id(), off.folder());
                }
                case PluginLoader.Rejected rejected -> {
                    rejected.info().ifPresent(info -> folderOfId.putIfAbsent(info.id(), rejected.folder()));
                    started.put(rejected.folder(), new Started(InstalledPlugin.Status.INCOMPATIBLE,
                            rejected.reason()));
                    showNotice(Notices.Level.ERROR,
                            Messages.get(MessageKey.PLUGIN_NOT_LOADED, rejected.name(), rejected.reason()));
                }
            }
        }
        running.forEach(plugin -> openDocuments.forEach(document -> {
            plugin.pluginScripts().opened(document, false);
            plugin.markers().opened(document);
        }));
        running.forEach(RunningPlugin::start);
        pluginsStarted = true;
        openDocuments.forEach(ScriptDocument::pluginsChanged);
        pluginModules = running.stream().map(RunningPlugin::modules).toList();
        catchErrorsOnFxThread();
        watchHangs();
        showWhyHungPluginsAreOff();
    }

    // ---- Plugins on the JavaFX thread ----

    /** How the workspace starts the editor again after a plugin hung. */
    @FunctionalInterface
    public interface Restarter {

        /**
         * Writes the backups and the session, starts the editor again and ends this one; called on a thread of its
         * own while the JavaFX thread hangs.
         *
         * @param withoutDevelopmentPlugin whether to start again without the plugin under development
         */
        void restart(boolean withoutDevelopmentPlugin);
    }

    /** Lets the workspace start the editor again when a plugin hung. */
    public void useRestarter(Restarter restarter) {
        this.restarter = restarter;
    }

    /**
     * An exception that code of a plugin throws on the JavaFX thread outside the editor's own calls, such as in a
     * task the plugin gave to {@code Platform.runLater}, is shown as the plugin's error; others go on as before.
     */
    private void catchErrorsOnFxThread() {
        Thread fx = Thread.currentThread();
        Thread.UncaughtExceptionHandler before = fx.getUncaughtExceptionHandler();
        fx.setUncaughtExceptionHandler((thread, error) -> pluginOf(error).ifPresentOrElse(
                plugin -> plugin.failed(error), () -> before.uncaughtException(thread, error)));
    }

    /** The running plugin with the id {@code id}, if it runs. On the JavaFX thread. */
    Optional<RunningPlugin> running(String id) {
        return running.stream().filter(plugin -> plugin.info().id().equals(id)).findFirst();
    }

    /** The plugin whose code threw {@code error}, or its cause. */
    private Optional<RunningPlugin> pluginOf(Throwable error) {
        for (Throwable cause = error; cause != null; cause = cause.getCause() == cause ? null : cause.getCause()) {
            Optional<String> id = HangCulprit.byStack(List.of(cause.getStackTrace()), pluginModules)
                    .map(HangCulprit.PluginModules::id);
            if (id.isPresent()) {
                return running.stream().filter(plugin -> plugin.info().id().equals(id.get())).findFirst();
            }
        }
        return Optional.empty();
    }

    /** Starts the watchdog of the JavaFX thread; call on the JavaFX thread. */
    private void watchHangs() {
        if (running.isEmpty()) {
            return;
        }
        Thread fx = Thread.currentThread();
        FxWatchdog[] made = new FxWatchdog[1];
        HangWindow window = new HangWindow(this::restartWithout, () -> made[0].waitAgain(),
                (culprit, busy) -> Platform.runLater(() -> showNotice(Notices.Level.WARNING,
                        HangWindow.freedNotice(culprit, busy))));
        made[0] = new FxWatchdog(Platform::runLater,
                () -> HangCulprit.find(fx.getStackTrace(), FxActivity.current(), pluginModules, WebNode.open()),
                window, HANG_THRESHOLD, HANG_INTERVAL, HANG_ASK_AGAIN);
        watchdog = made[0];
        watchdog.start();
    }

    /**
     * Switches off the plugins of {@code culprit} for the next start, with a note why, and starts the editor again.
     * Called on a thread of its own while the JavaFX thread hangs.
     */
    private void restartWithout(HangCulprit culprit) {
        Optional<String> development = developmentFolder().flatMap(PluginLoader::jarIn).flatMap(PluginHost::readInfo)
                .map(PluginInfo::id);
        Map<String, String> entries = new java.util.HashMap<>();
        String what = HangWindow.inShort(culprit);
        boolean withoutDevelopment = false;
        for (Map.Entry<String, String> plugin : culprit.plugins().entrySet()) {
            String id = plugin.getKey();
            if (development.filter(id::equals).isPresent()) {
                withoutDevelopment = true; // always on while it is developed: it is left out of the next start
                entries.put(hungNoticeKey(id), Messages.get(MessageKey.HANG_SWITCHED_OFF_DEVELOPMENT,
                        plugin.getValue(), what));
            } else {
                entries.put(enabledKey(id), "false");
                entries.put(hungNoticeKey(id), Messages.get(MessageKey.HANG_SWITCHED_OFF, plugin.getValue(), what));
            }
        }
        try {
            java.util.concurrent.CompletableFuture.runAsync(() -> SettingsFile.update(settingsFile, entries),
                    settingsSaver).get(SAVE_WAIT_SECONDS, java.util.concurrent.TimeUnit.SECONDS);
        } catch (java.util.concurrent.ExecutionException | java.util.concurrent.TimeoutException e) {
            LOG.log(System.Logger.Level.ERROR, "The hung plugins could not be switched off", e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        if (restarter != null) {
            restarter.restart(withoutDevelopment);
        }
    }

    /** Shows why plugins are off that hung before the last restart, once. */
    private void showWhyHungPluginsAreOff() {
        List<String> keys = savedSettings.stringPropertyNames().stream()
                .filter(key -> key.startsWith("plugins.") && key.endsWith(HUNG_NOTICE)).sorted().toList();
        if (keys.isEmpty()) {
            return;
        }
        keys.forEach(key -> showNotice(Notices.Level.WARNING, savedSettings.getProperty(key)));
        keys.forEach(management::remove);
        settingsSaver.execute(() -> SettingsFile.removeIf(settingsFile, keys::contains));
    }

    private static String hungNoticeKey(String id) {
        return "plugins." + id + HUNG_NOTICE;
    }

    /**
     * Whether the plugin {@code id} is installed and running. Until the plugins are started every plugin counts as
     * running, so that no script warns of a plugin before it is known whether it is there.
     */
    public PluginPresence presence(String id) {
        if (!pluginsStarted) {
            return PluginPresence.RUNNING;
        }
        Path folder = folderOfId.get(id);
        if (folder == null) {
            return PluginPresence.NOT_INSTALLED;
        }
        Started was = started.get(folder);
        return was != null && was.status() == InstalledPlugin.Status.ACTIVE ? PluginPresence.RUNNING
                : PluginPresence.NOT_RUNNING;
    }

    /** The ids of the plugins that are running. */
    public Set<String> runningPlugins() {
        return folderOfId.keySet().stream().filter(id -> presence(id) == PluginPresence.RUNNING)
                .collect(Collectors.toCollection(TreeSet::new));
    }

    /** Stops the plugins; the editor is closing. */
    public void stop() {
        if (watchdog != null) {
            watchdog.stop();
        }
        running.forEach(plugin -> plugin.stop(STOP_MILLIS));
        background.shutdownNow();
    }

    /** The plugin in {@code folder} failed in its start and stays off. Call from any thread. */
    void startFailed(Path folder, String reason) {
        Platform.runLater(() -> {
            started.put(folder, new Started(InstalledPlugin.Status.FAILED, reason));
            openDocuments.forEach(ScriptDocument::pluginsChanged);
        });
    }

    /** The folder of the plugin under development, if the editor was started with one. */
    private static Optional<Path> developmentFolder() {
        return Optional.ofNullable(System.getProperty(DEVELOPMENT_PROPERTY)).filter(folder -> !folder.isBlank())
                .map(Path::of);
    }

    /** Whether {@code id} is the plugin under development in {@code folder}. */
    private static boolean isDevelopment(String id, Path folder) {
        return PluginLoader.jarIn(folder).flatMap(PluginHost::readInfo).map(PluginInfo::id).filter(id::equals)
                .isPresent();
    }

    /** What the plugin in {@code folder} asks for: granted to a plugin under development. */
    private static Set<String> requested(Path folder) {
        return PluginLoader.jarIn(folder).flatMap(PluginHost::readInfo)
                .<Set<String>>map(info -> Set.copyOf(info.permissions())).orElse(Set.of());
    }

    private boolean isOn(String id) {
        return !"false".equals(management.getProperty(enabledKey(id), "").strip());
    }

    private Set<String> granted(String id) {
        return Arrays.stream(management.getProperty(permissionsKey(id), "").split(","))
                .map(String::strip).filter(permission -> !permission.isEmpty())
                .collect(Collectors.toCollection(TreeSet::new));
    }

    private static String enabledKey(String id) {
        return "plugins." + id + ".enabled";
    }

    private static String permissionsKey(String id) {
        return "plugins." + id + ".permissions";
    }

    // ---- The management, on the JavaFX thread ----

    /** Every plugin in the plugins folder, with what the user changed since the start. */
    public List<InstalledPlugin> installed() {
        List<InstalledPlugin> plugins = new ArrayList<>();
        for (Path folder : PluginLoader.folders(directory)) {
            Optional<PluginInfo> info = PluginLoader.jarIn(folder).flatMap(PluginHost::readInfo);
            Started was = started.getOrDefault(folder, new Started(InstalledPlugin.Status.NEW, ""));
            plugins.add(new InstalledPlugin(folder, info, was.status(), was.detail(),
                    info.map(plugin -> isOn(plugin.id())).orElse(false),
                    info.map(plugin -> granted(plugin.id())).orElse(Set.of()),
                    Optional.ofNullable(changes.get(folder))));
        }
        return plugins;
    }

    private static Optional<PluginInfo> readInfo(Path jar) {
        try {
            return Optional.of(PluginLoader.info(jar));
        } catch (PluginLoader.NotAPlugin e) {
            return e.info();
        }
    }

    /**
     * What the plugin JAR {@code jar} would install, checked as if the user granted what it asks for.
     *
     * @throws PluginLoader.NotAPlugin if it cannot be installed, with the reason
     */
    PluginInfo inspect(Path jar) throws PluginLoader.NotAPlugin {
        PluginInfo info = PluginLoader.info(jar);
        return loader.inspect(jar, Set.copyOf(info.permissions()));
    }

    /** The installed plugin with the id of {@code info}, if there is one: the plugin would be updated. */
    Optional<InstalledPlugin> installedWithId(PluginInfo info) {
        return installed().stream().filter(plugin -> plugin.info().map(PluginInfo::id).filter(info.id()::equals)
                .isPresent()).findFirst();
    }

    /**
     * Installs the plugin in {@code jar}, switched on, with the permissions it asks for: the user agreed to them.
     * It replaces an installed plugin with the same id.
     */
    void install(PluginInfo info, Path jar) throws IOException {
        Optional<InstalledPlugin> replaced = installedWithId(info);
        Path folder = PluginFiles.install(directory, info.id(), jar,
                replaced.map(InstalledPlugin::folder).orElse(null));
        changes.remove(replaced.map(InstalledPlugin::folder).orElse(folder));
        changes.put(folder, replaced.isPresent() ? InstalledPlugin.Change.UPDATED : InstalledPlugin.Change.INSTALLED);
        folderOfId.put(info.id(), folder);
        Map<String, String> entries = Map.of(enabledKey(info.id()), "true",
                permissionsKey(info.id()), String.join(",", new TreeSet<>(info.permissions())));
        entries.forEach(management::setProperty);
        settingsSaver.execute(() -> SettingsFile.update(settingsFile, entries));
        restartNeeded.set(true);
    }

    /** Switches the plugin on or off for the next start. */
    void switchOn(InstalledPlugin plugin, boolean on) {
        PluginInfo info = plugin.info().orElseThrow();
        management.setProperty(enabledKey(info.id()), Boolean.toString(on));
        settingsSaver.execute(() -> SettingsFile.update(settingsFile, Map.of(enabledKey(info.id()),
                Boolean.toString(on))));
        boolean wasOn = plugin.status() != InstalledPlugin.Status.OFF;
        InstalledPlugin.Change change = changes.get(plugin.folder());
        if (change == InstalledPlugin.Change.INSTALLED || change == InstalledPlugin.Change.UPDATED) {
            // stays what it is: it starts, or not, with the next start anyway
        } else if (on == wasOn) {
            changes.remove(plugin.folder()); // back as it was at the start
        } else {
            changes.put(plugin.folder(), on ? InstalledPlugin.Change.SWITCHED_ON : InstalledPlugin.Change.SWITCHED_OFF);
        }
        restartNeeded.set(true);
    }

    /**
     * Removes the plugin. Its own data and settings go too if {@code withData}; else they stay for when it is
     * installed again.
     */
    void remove(InstalledPlugin plugin, boolean withData) throws IOException {
        PluginFiles.deleteAll(plugin.folder());
        changes.remove(plugin.folder());
        plugin.info().map(PluginInfo::id).ifPresent(id -> {
            folderOfId.remove(id, plugin.folder());
            management.remove(enabledKey(id));
            management.remove(permissionsKey(id));
            String installation = "plugins." + id + ".";
            String own = "plugin." + id + ".";
            String shortcuts = "shortcut.plugin." + id + ".";
            settingsSaver.execute(() -> SettingsFile.removeIf(settingsFile, key -> key.startsWith(installation)
                    || withData && (key.startsWith(own) || key.startsWith(shortcuts))));
            if (withData) {
                Path data = dataDirectory.resolve(id);
                settingsSaver.execute(() -> PluginFiles.deleteAllUnchecked(data));
            }
        });
        restartNeeded.set(true);
    }

    /** Whether something was changed that takes effect only with the next start. */
    public ReadOnlyBooleanProperty restartNeededProperty() {
        return restartNeeded.getReadOnlyProperty();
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

    /** Opens the script of a source in a window; given by the workspace. */
    @FunctionalInterface
    public interface SourceOpener {
        ScriptDocument open(EditorWindow window, ScriptSource source, String text);
    }

    /** From now on plugins open the scripts of their sources with {@code opener}. */
    public void useSourceOpener(SourceOpener opener) {
        this.sourceOpener = opener;
    }

    /** Opens the script of {@code source} in the window in front; none without a window. On the JavaFX thread. */
    Optional<ScriptDocument> openSource(ScriptSource source, String text) {
        if (sourceOpener == null) {
            return Optional.empty();
        }
        return sources.frontWindow().map(window -> sourceOpener.open(window, source, text));
    }

    public void documentAdded(ScriptDocument document) {
        sources.documentAdded(document);
        openDocuments.add(document);
        document.usePluginPresence(this::presence);
        running.forEach(plugin -> {
            plugin.pluginScripts().opened(document, true);
            plugin.markers().opened(document);
        });
    }

    public void documentClosed(ScriptDocument document) {
        sources.documentClosed(document);
        openDocuments.remove(document);
        running.forEach(plugin -> {
            plugin.pluginScripts().closed(document);
            plugin.markers().closed(document);
        });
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
