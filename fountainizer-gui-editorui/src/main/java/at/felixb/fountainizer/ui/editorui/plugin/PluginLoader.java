package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Plugin;
import at.felixb.fountainizer.plugin.PluginInfo;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.lang.module.Configuration;
import java.lang.module.FindException;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.lang.module.ResolutionException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.jar.JarFile;
import java.util.stream.Stream;

/**
 * Finds the plugins in {@code ~/.fountainizer/plugins/} and loads each into a module layer of its own: one folder per plugin, with the plugin's JAR and beside it {@code lib/} with its libraries.
 * <p>
 * Before a plugin is loaded, or installed, its JAR is checked ({@link #inspect}): it says who it is in
 * {@link #PROPERTIES}, needs this major version of the plugin API, is a Java module that provides a plugin, and
 * requires nothing it may not have: the plugin API, {@code fountainizer.api}, the JDK and its own libraries, JavaFX
 * only with the permission "javafx", and no other module of the editor.
 * <p>
 * The plugin itself is not made here: that runs the plugin's code, which belongs on the plugin's thread.
 */
final class PluginLoader {

    /** The version of the plugin API this editor has; a plugin needs the same major version. */
    static final String API_VERSION = "2.0";
    static final String PROPERTIES = "META-INF/fountainizer-plugin.properties";
    static final String JAVAFX_PERMISSION = "javafx";

    private static final System.Logger LOG = System.getLogger(PluginLoader.class.getName());
    private static final Set<String> ALLOWED = Set.of("fountainizer.plugin.api", "fountainizer.api");
    /** An id is also the name of the plugin's folders: nothing in it may lead elsewhere. */
    private static final String ID_PATTERN = "[a-z0-9][a-z0-9.\\-]*";

    /** What came of one folder. */
    sealed interface Result permits Loaded, SwitchedOff, Rejected {

        /** The plugin's folder. */
        Path folder();
    }

    /**
     * A plugin that can be started.
     *
     * @param plugin  makes the plugin; to be called on the plugin's thread
     * @param granted the permissions the plugin has
     */
    record Loaded(Path folder, PluginInfo info, ServiceLoader.Provider<Plugin> plugin, Set<String> granted)
            implements Result {
    }

    /** A plugin the user switched off. */
    record SwitchedOff(Path folder, PluginInfo info) implements Result {
    }

    /**
     * A plugin that is not loaded.
     *
     * @param info   what it says about itself, if that could be read
     * @param reason why, for the user
     */
    record Rejected(Path folder, Optional<PluginInfo> info, String reason) implements Result {

        /** The plugin's name, or its folder's if the name is not known. */
        String name() {
            return info.map(PluginInfo::name).orElse(folder.getFileName().toString());
        }
    }

    /** A JAR that is not a plugin this editor can load; the message says why, for the user. */
    static final class NotAPlugin extends Exception {

        /** What the JAR says about itself, if that could be read. */
        private final transient PluginInfo info;

        NotAPlugin(String reason, PluginInfo info) {
            super(reason);
            this.info = info;
        }

        Optional<PluginInfo> info() {
            return Optional.ofNullable(info);
        }
    }

    private final ModuleLayer parent;

    /** @param parent the layer of the editor's modules; the plugins' layers are made on top of it */
    PluginLoader(ModuleLayer parent) {
        this.parent = parent;
    }

    // ---- Checking a JAR ----

    /**
     * What the plugin JAR {@code jar} says about itself, once it is checked. Its libraries are not looked at: they
     * are checked when the plugin is loaded.
     *
     * @param granted the permissions the plugin has, or will have once it is installed
     * @throws NotAPlugin if it is not a plugin this editor can load
     */
    PluginInfo inspect(Path jar, Set<String> granted) throws NotAPlugin {
        PluginInfo info = info(jar);
        ModuleDescriptor descriptor = descriptor(jar, info);
        boolean providesPlugin = descriptor.provides().stream()
                .anyMatch(provides -> provides.service().equals(Plugin.class.getName()));
        if (!providesPlugin) {
            throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_NO_PROVIDER), info);
        }
        Optional<String> refused = refusal(descriptor, ModuleFinder.of(jar), granted);
        if (refused.isPresent()) {
            throw new NotAPlugin(refused.get(), info);
        }
        return info;
    }

    /** What {@link #PROPERTIES} in {@code jar} says, checked: the id, and the API version. */
    static PluginInfo info(Path jar) throws NotAPlugin {
        Properties properties;
        try {
            properties = properties(jar).orElseThrow(() ->
                    new NotAPlugin(Messages.get(MessageKey.PLUGIN_NO_PROPERTIES), null));
        } catch (IOException e) {
            throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_BROKEN, e.getMessage()), null);
        }
        PluginInfo info = info(properties);
        if (!info.id().matches(ID_PATTERN)) {
            throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_BAD_ID, info.id()), info);
        }
        if (!major(info.api()).equals(major(API_VERSION))) {
            throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_API_VERSION, info.api(), API_VERSION), info);
        }
        return info;
    }

    /** The module in {@code jar}: a real one, with a module-info. */
    private static ModuleDescriptor descriptor(Path jar, PluginInfo info) throws NotAPlugin {
        try {
            List<ModuleReference> modules = new ArrayList<>(ModuleFinder.of(jar).findAll());
            if (modules.size() != 1 || modules.getFirst().descriptor().isAutomatic()) {
                throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_NO_MODULE), info);
            }
            return modules.getFirst().descriptor();
        } catch (FindException e) {
            throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_BROKEN, e.getMessage()), info);
        }
    }

    /** Why {@code module} may not be loaded; empty if it may. */
    private Optional<String> refusal(ModuleDescriptor module, ModuleFinder plugin, Set<String> granted) {
        for (ModuleDescriptor.Requires requires : module.requires()) {
            Optional<String> refused = refusal(requires.name(), plugin, granted);
            if (refused.isPresent()) {
                return refused;
            }
        }
        return Optional.empty();
    }

    /** Why a module of the plugin may not require {@code required}; empty if it may. */
    private Optional<String> refusal(String required, ModuleFinder plugin, Set<String> granted) {
        if (plugin.find(required).isPresent() || ALLOWED.contains(required)
                || required.startsWith("java.") || required.startsWith("jdk.")) {
            return Optional.empty();
        }
        if (required.startsWith("javafx.") || required.equals("fountainizer.plugin.api.fx")) {
            return granted.contains(JAVAFX_PERMISSION) ? Optional.empty()
                    : Optional.of(Messages.get(MessageKey.PLUGIN_JAVAFX, required));
        }
        if (parent.findModule(required).isPresent()) {
            return Optional.of(Messages.get(MessageKey.PLUGIN_EDITOR_MODULE, required));
        }
        return Optional.empty(); // a module nobody has: the layer cannot be made, which says so
    }

    // ---- Loading ----

    /**
     * Every plugin in {@code directory}, by the names of their folders.
     *
     * @param enabled whether the plugin with an id is switched on
     * @param granted the permissions the user granted to the plugin with an id
     */
    List<Result> loadAll(Path directory, Predicate<String> enabled, Function<String, Set<String>> granted) {
        return loadAll(folders(directory), enabled, granted);
    }

    /**
     * The plugins in {@code folders}, in this order; of two with the same id, the first is loaded.
     *
     * @param enabled whether the plugin with an id is switched on
     * @param granted the permissions the user granted to the plugin with an id
     */
    List<Result> loadAll(List<Path> folders, Predicate<String> enabled, Function<String, Set<String>> granted) {
        List<Result> results = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Path folder : folders) {
            Result result = load(folder, enabled, granted, ids);
            if (result instanceof Rejected rejected) {
                LOG.log(System.Logger.Level.WARNING, "The plugin {0} was not loaded: {1}", rejected.name(),
                        rejected.reason());
            }
            results.add(result);
        }
        return results;
    }

    /** The folders of the plugins in {@code directory}, by name; none if there is no such folder. */
    static List<Path> folders(Path directory) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        try (Stream<Path> children = Files.list(directory)) {
            return children.filter(Files::isDirectory)
                    .filter(folder -> !folder.getFileName().toString().startsWith(".")) // being installed
                    .sorted().toList();
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The plugins in " + directory + " could not be listed", e);
            return List.of();
        }
    }

    private Result load(Path folder, Predicate<String> enabled, Function<String, Set<String>> granted,
                        Set<String> ids) {
        Optional<Path> jar = jarIn(folder);
        if (jar.isEmpty()) {
            return new Rejected(folder, Optional.empty(), Messages.get(MessageKey.PLUGIN_NO_JAR, folder));
        }
        PluginInfo info;
        try {
            info = info(jar.get());
        } catch (NotAPlugin e) {
            return new Rejected(folder, e.info(), e.getMessage());
        }
        if (!ids.add(info.id())) {
            return new Rejected(folder, Optional.of(info), Messages.get(MessageKey.PLUGIN_SAME_ID, info.id()));
        }
        if (!enabled.test(info.id())) {
            return new SwitchedOff(folder, info);
        }
        try {
            inspect(jar.get(), granted.apply(info.id()));
            return layer(folder, info, jar.get(), folder.resolve("lib"), granted.apply(info.id()));
        } catch (NotAPlugin e) {
            return new Rejected(folder, Optional.of(info), e.getMessage());
        } catch (FindException | ResolutionException | LayerInstantiationException | ServiceConfigurationError e) {
            return new Rejected(folder, Optional.of(info), Messages.get(MessageKey.PLUGIN_BROKEN, e.getMessage()));
        }
    }

    /** The layer with the plugin and its libraries, after the check of what the libraries require. */
    private Result layer(Path folder, PluginInfo info, Path jar, Path libraries, Set<String> granted) {
        ModuleFinder finder = Files.isDirectory(libraries) ? ModuleFinder.of(jar, libraries) : ModuleFinder.of(jar);
        for (ModuleReference module : finder.findAll()) {
            Optional<String> refused = refusal(module.descriptor(), finder, granted);
            if (refused.isPresent()) {
                return new Rejected(folder, Optional.of(info), refused.get());
            }
        }
        String name = ModuleFinder.of(jar).findAll().iterator().next().descriptor().name();
        Configuration configuration = Configuration.resolve(finder, List.of(parent.configuration()),
                ModuleFinder.of(), Set.of(name));
        ModuleLayer layer = ModuleLayer.defineModulesWithOneLoader(configuration, List.of(parent),
                PluginLoader.class.getClassLoader()).layer();
        return ServiceLoader.load(layer, Plugin.class).stream()
                .filter(provider -> provider.type().getModule().getLayer() == layer)
                .findFirst()
                .<Result>map(provider -> new Loaded(folder, info, provider, Set.copyOf(granted)))
                .orElseGet(() -> new Rejected(folder, Optional.of(info),
                        Messages.get(MessageKey.PLUGIN_NO_PROVIDER)));
    }

    // ---- The JAR and its properties ----

    /** The plugin's JAR: the first one directly in the folder, by name. */
    static Optional<Path> jarIn(Path folder) {
        try (Stream<Path> files = Files.list(folder)) {
            return files.filter(file -> file.getFileName().toString().endsWith(".jar") && Files.isRegularFile(file))
                    .sorted().findFirst();
        } catch (IOException e) {
            return Optional.empty();
        }
    }

    private static Optional<Properties> properties(Path jar) throws IOException {
        try (JarFile file = new JarFile(jar.toFile())) {
            var entry = file.getJarEntry(PROPERTIES);
            if (entry == null) {
                return Optional.empty();
            }
            Properties properties = new Properties();
            try (InputStream in = file.getInputStream(entry)) {
                properties.load(new InputStreamReader(in, StandardCharsets.UTF_8));
            }
            return Optional.of(properties);
        }
    }

    /** What {@link #PROPERTIES} says about the plugin. */
    static PluginInfo info(Properties properties) throws NotAPlugin {
        List<String> permissions = Arrays.stream(properties.getProperty("permissions", "").split(","))
                .map(String::strip).filter(permission -> !permission.isEmpty()).toList();
        return new PluginInfo(required(properties, "id"), required(properties, "name"),
                required(properties, "version"), properties.getProperty("author", "").strip(),
                properties.getProperty("description", "").strip(),
                Optional.ofNullable(properties.getProperty("website")).map(String::strip)
                        .filter(website -> !website.isEmpty()),
                required(properties, "api"), permissions);
    }

    private static String required(Properties properties, String key) throws NotAPlugin {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new NotAPlugin(Messages.get(MessageKey.PLUGIN_MISSING_PROPERTY, key), null);
        }
        return value.strip();
    }

    private static String major(String version) {
        return version.split("\\.", 2)[0].strip();
    }
}
