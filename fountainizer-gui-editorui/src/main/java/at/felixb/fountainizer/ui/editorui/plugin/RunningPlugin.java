package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.extension.ParserExtensionException;
import at.felixb.fountainizer.plugin.export.Exports;
import at.felixb.fountainizer.ui.editorui.print.PluginFormats;
import at.felixb.fountainizer.plugin.Plugin;
import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.PluginInfo;
import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.action.Actions;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.plugin.internal.Values;
import at.felixb.fountainizer.plugin.script.Scripts;
import at.felixb.fountainizer.plugin.settings.PluginSettings;
import at.felixb.fountainizer.plugin.ui.Ui;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.extension.Origin;
import at.felixb.fountainizer.ui.editorui.script.ParserExtensions;
import at.felixb.fountainizer.ui.editorui.settings.Command;
import at.felixb.fountainizer.ui.editorui.window.Extensions;
import at.felixb.fountainizer.ui.editorui.window.Notices;
import javafx.application.Platform;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Properties;
import java.util.ResourceBundle;
import java.util.Set;
import java.util.Optional;
import java.util.ServiceLoader;
import java.util.concurrent.Executor;

/**
 * One plugin in the editor: its thread, the context it is started with, and everything it added.
 * An error of the plugin is caught and shown; one in {@link Plugin#start} takes away everything the plugin added
 * and leaves it off for the session.
 */
final class RunningPlugin implements PluginContext {

    private static final System.Logger LOG = System.getLogger(RunningPlugin.class.getName());
    /** Errors of a plugin are shown at most this often; the log has all of them. */
    private static final long NOTICE_PAUSE_MILLIS = 30_000;

    private final PluginInfo info;
    private final Set<String> granted;
    private final Path folder;
    private final ServiceLoader.Provider<Plugin> provider;
    private final Origin origin;
    private final PluginHost host;
    private final PluginThread thread;
    private final Executor background;
    private final EditorParts parts = new EditorParts();
    private final PluginActions actions;
    private final PluginUi ui;
    private final PluginScripts scripts;
    private final PluginParsing parsing;
    private final PluginMarkers markers;
    private final PluginExports exports;
    private final StoredSettings settings;
    private final ResourceBundle messages;
    private final StoredSecrets secrets;
    /** Made on the JavaFX thread, when it is first needed there. */
    private PluginMenus menus;
    /** Set on the plugin's thread once it is made. */
    private Plugin plugin;
    private volatile long lastNotice;

    RunningPlugin(PluginLoader.Loaded loaded, PluginHost host) {
        this.info = loaded.info();
        this.granted = loaded.granted();
        this.folder = loaded.folder();
        this.provider = loaded.plugin();
        this.origin = Origin.plugin(info.id());
        this.host = host;
        this.thread = new PluginThread(info.id(), info.name(), this::failed);
        this.background = work -> host.background().execute(() -> {
            try {
                work.run();
            } catch (Throwable e) {
                failed(e);
            }
        });
        this.actions = new PluginActions(this);
        this.ui = new PluginUi(this);
        this.scripts = new PluginScripts(this,
                Values.scoped(thread, Scope.GLOBAL, host.sources()::selectedParserResult));
        this.markers = new PluginMarkers(thread, this::markerFailed);
        this.parsing = new PluginParsing(info.id(), ParserExtensions.shared(), markers, parts::hold,
                this::extensionFailed);
        this.exports = new PluginExports(info.id(), info.name(), PluginFormats.shared(), parts::hold);
        this.settings = new StoredSettings(info.id(), host.savedSettings(), host.settingsFile(), host.settingsSaver(),
                thread);
        this.messages = PluginMessages.load(provider.type().getModule(), Locale.getDefault());
        this.secrets = new StoredSecrets(host.dataDirectory().resolve(info.id()));
    }

    // ---- Lifecycle ----

    /** Makes the plugin and starts it, on its thread. */
    void start() {
        thread.execute(() -> {
            try {
                plugin = provider.get();
                plugin.start(this);
                LOG.log(System.Logger.Level.INFO, "The plugin {0} {1} started", info.id(), info.version());
            } catch (Throwable e) {
                LOG.log(System.Logger.Level.ERROR, "The plugin " + info.id() + " failed to start", e);
                Platform.runLater(parts::removeAll);
                host.startFailed(folder, text(e));
                showNotice(Notices.Level.ERROR, Messages.get(MessageKey.PLUGIN_START_FAILED, info.name(), text(e)));
                plugin = null;
                thread.stop(0); // what is still waiting runs, nothing more
            }
        });
    }

    /** Stops the plugin, on its thread, and waits a moment for it; the editor is closing. */
    void stop(long millis) {
        thread.execute(() -> {
            if (plugin != null) {
                plugin.stop();
            }
        });
        thread.stop(millis);
    }

    /** What the plugin threw, other than when it starts: shown, but the plugin goes on. Any thread. */
    void failed(Throwable e) {
        LOG.log(System.Logger.Level.ERROR, "The plugin " + info.id() + " had an error", e);
        long now = System.currentTimeMillis();
        if (now - lastNotice > NOTICE_PAUSE_MILLIS) {
            lastNotice = now;
            showNotice(Notices.Level.ERROR, Messages.get(MessageKey.PLUGIN_ERROR, info.name(), text(e)));
        }
    }

    /** One of the plugin's parser extensions threw while parsing; the editor switched it off. Any thread. */
    private void extensionFailed(ParserExtensionException e) {
        LOG.log(System.Logger.Level.ERROR, "A parser extension of the plugin " + info.id() + " failed", e);
        Throwable cause = e.getCause() != null ? e.getCause() : e;
        showNotice(Notices.Level.ERROR, Messages.get(MessageKey.PLUGIN_PARSER_FAILED, info.name(), text(cause)));
    }

    /** One of the plugin's markers threw or gave wrong marks; the editor switched it off. Any thread. */
    private void markerFailed(Throwable e) {
        LOG.log(System.Logger.Level.ERROR, "A marker of the plugin " + info.id() + " failed", e);
        showNotice(Notices.Level.ERROR, Messages.get(MessageKey.PLUGIN_MARKER_FAILED, info.name(), text(e)));
    }

    private static String text(Throwable e) {
        return e.getMessage() != null ? e.getClass().getSimpleName() + ": " + e.getMessage()
                : e.getClass().getSimpleName();
    }

    // ---- For the parts of the plugin ----

    Origin origin() {
        return origin;
    }

    PluginThread thread() {
        return thread;
    }

    EditorParts parts() {
        return parts;
    }

    /** Where the plugin's menu entries go; on the JavaFX thread. */
    PluginMenus menus() {
        if (menus == null) {
            menus = new PluginMenus(extensions().menus(), origin, info.name());
        }
        return menus;
    }

    /** The section of the plugin's commands among the shortcuts. */
    Command.Section section() {
        return actions.section();
    }

    /** The modules of the plugin's layer, to tell its code on a stack. */
    HangCulprit.PluginModules modules() {
        Module own = provider.type().getModule();
        Set<String> names = own.getLayer() == null ? Set.of(own.getName())
                : own.getLayer().modules().stream().map(Module::getName).collect(java.util.stream.Collectors.toSet());
        return new HangCulprit.PluginModules(info.id(), info.name(), own.getName(), names);
    }

    /** The permissions the plugin has. */
    Set<String> granted() {
        return granted;
    }

    /**
     * The bytes of the file {@code path} in the plugin's JAR, if it has one; any file, also one in a package of the
     * plugin, but not a folder.
     */
    Optional<byte[]> file(String path) {
        Module module = provider.type().getModule();
        Optional<java.lang.module.ResolvedModule> resolved = Optional.ofNullable(module.getLayer())
                .flatMap(layer -> layer.configuration().findModule(module.getName()));
        if (resolved.isEmpty() || path.endsWith("/")) {
            return Optional.empty();
        }
        try (java.lang.module.ModuleReader reader = resolved.get().reference().open()) {
            Optional<java.io.InputStream> in = reader.open(path);
            if (in.isEmpty()) {
                return Optional.empty();
            }
            try (java.io.InputStream stream = in.get()) {
                return Optional.of(stream.readAllBytes());
            }
        } catch (java.io.IOException e) {
            return Optional.empty();
        }
    }

    PluginHost host() {
        return host;
    }

    EditorSources sources() {
        return host.sources();
    }

    Extensions extensions() {
        return host.extensions();
    }

    /** The editor's settings as they were read at the start, with the shortcuts of the plugin's actions. */
    Properties savedSettings() {
        return host.savedSettings();
    }

    /** Shows a notice in the window in front. Call from any thread. */
    void showNotice(Notices.Level level, String text) {
        host.showNotice(level, text);
    }

    // ---- The context of the plugin ----

    @Override
    public PluginInfo info() {
        return info;
    }

    @Override
    public Actions actions() {
        return actions;
    }

    @Override
    public Ui ui() {
        return ui;
    }

    @Override
    public Scripts scripts() {
        return scripts;
    }

    @Override
    public PluginParsing parsing() {
        return parsing;
    }

    @Override
    public Exports exports() {
        return exports;
    }

    /** The open scripts as this plugin sees them; told of opening and closing by the host. */
    PluginScripts pluginScripts() {
        return scripts;
    }

    /** The plugin's markers; told on the JavaFX thread which scripts are open. */
    PluginMarkers markers() {
        return markers;
    }

    @Override
    public PluginSettings settings() {
        return settings;
    }

    @Override
    public Path dataDirectory() {
        Path folder = host.dataDirectory().resolve(info.id());
        try {
            Files.createDirectories(folder);
        } catch (IOException e) {
            throw new UncheckedIOException("The data folder of the plugin cannot be made: " + folder, e);
        }
        return folder;
    }

    @Override
    public StoredSecrets secrets() {
        return secrets;
    }

    @Override
    public ResourceBundle messages() {
        return messages;
    }

    @Override
    public Executor background() {
        return background;
    }

    @Override
    public Executor pluginThread() {
        return thread;
    }

    @Override
    public <T> Variable<T> createVariable(T initialValue) {
        return Values.variable(thread, initialValue);
    }
}
