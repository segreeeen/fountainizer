package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.Plugin;
import at.hsol.fountainizer.plugin.PluginInfo;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;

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
 * Finds the plugins in {@code ~/.fountainizer/plugins/} and loads each into a module layer of its own (plugin spec,
 * 5.1): one folder per plugin, with the plugin's JAR and beside it {@code lib/} with its libraries. Before the layer
 * is made, the modules of the plugin are checked: they may require the plugin API, {@code fountainizer.api}, the
 * JDK and each other, JavaFX only with the permission "javafx", and no other module of the editor (6.3, 6.5).
 * <p>
 * The plugin itself is not made here: that runs the plugin's code, which belongs on the plugin's thread.
 */
final class PluginLoader {

    /** The version of the plugin API this editor has (spec, 5.3); a plugin needs the same major version. */
    static final String API_VERSION = "1.0";
    static final String PROPERTIES = "META-INF/fountainizer-plugin.properties";

    private static final System.Logger LOG = System.getLogger(PluginLoader.class.getName());
    private static final Set<String> ALLOWED = Set.of("fountainizer.plugin.api", "fountainizer.api");
    private static final String JAVAFX_PERMISSION = "javafx";

    /** What came of one folder. */
    sealed interface Result permits Loaded, Rejected {
    }

    /**
     * A plugin that can be started.
     *
     * @param plugin makes the plugin; to be called on the plugin's thread
     */
    record Loaded(PluginInfo info, ServiceLoader.Provider<Plugin> plugin) implements Result {
    }

    /**
     * A plugin that is not loaded.
     *
     * @param name   the plugin's name, or its folder's if the name is not known
     * @param reason why, for the user
     */
    record Rejected(String name, String reason) implements Result {
    }

    private final ModuleLayer parent;

    /** @param parent the layer of the editor's modules; the plugins' layers are made on top of it */
    PluginLoader(ModuleLayer parent) {
        this.parent = parent;
    }

    /**
     * Every plugin in {@code directory}, by the names of their folders.
     *
     * @param enabled whether the plugin with an id is switched on; those that are not are left out
     * @param granted the permissions the user granted to the plugin with an id (spec, 4.4)
     */
    List<Result> loadAll(Path directory, Predicate<String> enabled, Function<String, Set<String>> granted) {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<Path> folders;
        try (Stream<Path> children = Files.list(directory)) {
            folders = children.filter(Files::isDirectory).sorted().toList();
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The plugins in " + directory + " could not be listed", e);
            return List.of();
        }
        List<Result> results = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Path folder : folders) {
            Result result = load(folder, enabled, granted, ids);
            if (result != null) {
                results.add(result);
            }
        }
        return results;
    }

    /** The plugin in {@code folder}; null if it is switched off. */
    private Result load(Path folder, Predicate<String> enabled, Function<String, Set<String>> granted,
                        Set<String> ids) {
        String folderName = folder.getFileName().toString();
        Optional<Path> jar = jarIn(folder);
        if (jar.isEmpty()) {
            return rejected(folderName, Messages.get(MessageKey.PLUGIN_NO_JAR, folder));
        }
        PluginInfo info;
        try {
            Optional<Properties> properties = properties(jar.get());
            if (properties.isEmpty()) {
                return rejected(folderName, Messages.get(MessageKey.PLUGIN_NO_PROPERTIES));
            }
            info = info(properties.get());
        } catch (MissingProperty e) {
            return rejected(folderName, Messages.get(MessageKey.PLUGIN_MISSING_PROPERTY, e.getMessage()));
        } catch (IOException e) {
            return rejected(folderName, Messages.get(MessageKey.PLUGIN_BROKEN, e.getMessage()));
        }
        if (!enabled.test(info.id())) {
            return null;
        }
        if (!ids.add(info.id())) {
            return rejected(info.name(), Messages.get(MessageKey.PLUGIN_SAME_ID, info.id()));
        }
        if (!major(info.api()).equals(major(API_VERSION))) {
            return rejected(info.name(), Messages.get(MessageKey.PLUGIN_API_VERSION, info.api(), API_VERSION));
        }
        try {
            return layer(info, jar.get(), folder.resolve("lib"), granted.apply(info.id()));
        } catch (FindException | ResolutionException | LayerInstantiationException | ServiceConfigurationError e) {
            return rejected(info.name(), Messages.get(MessageKey.PLUGIN_BROKEN, e.getMessage()));
        }
    }

    /** The layer with the plugin and its libraries, after the check of what they require. */
    private Result layer(PluginInfo info, Path jar, Path libraries, Set<String> granted) {
        List<ModuleReference> own = new ArrayList<>(ModuleFinder.of(jar).findAll());
        if (own.size() != 1 || own.getFirst().descriptor().isAutomatic()) {
            return rejected(info.name(), Messages.get(MessageKey.PLUGIN_NO_MODULE));
        }
        String name = own.getFirst().descriptor().name();
        ModuleFinder finder = Files.isDirectory(libraries) ? ModuleFinder.of(jar, libraries) : ModuleFinder.of(jar);
        for (ModuleReference module : finder.findAll()) {
            for (ModuleDescriptor.Requires requires : module.descriptor().requires()) {
                Optional<String> refused = refusal(requires.name(), finder, granted);
                if (refused.isPresent()) {
                    return rejected(info.name(), refused.get());
                }
            }
        }
        Configuration configuration = Configuration.resolve(finder, List.of(parent.configuration()),
                ModuleFinder.of(), Set.of(name));
        ModuleLayer layer = ModuleLayer.defineModulesWithOneLoader(configuration, List.of(parent),
                PluginLoader.class.getClassLoader()).layer();
        return ServiceLoader.load(layer, Plugin.class).stream()
                .filter(provider -> provider.type().getModule().getLayer() == layer)
                .findFirst()
                .<Result>map(provider -> new Loaded(info, provider))
                .orElseGet(() -> rejected(info.name(), Messages.get(MessageKey.PLUGIN_NO_PROVIDER)));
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

    private static Rejected rejected(String name, String reason) {
        LOG.log(System.Logger.Level.WARNING, "The plugin {0} was not loaded: {1}", name, reason);
        return new Rejected(name, reason);
    }

    /** The plugin's JAR: the first one directly in the folder, by name. */
    private static Optional<Path> jarIn(Path folder) {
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
    static PluginInfo info(Properties properties) throws MissingProperty {
        List<String> permissions = Arrays.stream(properties.getProperty("permissions", "").split(","))
                .map(String::strip).filter(permission -> !permission.isEmpty()).toList();
        return new PluginInfo(required(properties, "id"), required(properties, "name"),
                required(properties, "version"), properties.getProperty("author", "").strip(),
                properties.getProperty("description", "").strip(),
                Optional.ofNullable(properties.getProperty("website")).map(String::strip)
                        .filter(website -> !website.isEmpty()),
                required(properties, "api"), permissions);
    }

    private static String required(Properties properties, String key) throws MissingProperty {
        String value = properties.getProperty(key);
        if (value == null || value.isBlank()) {
            throw new MissingProperty(key);
        }
        return value.strip();
    }

    private static String major(String version) {
        return version.split("\\.", 2)[0].strip();
    }

    /** {@link #PROPERTIES} lacks an entry; the message is its key. */
    static final class MissingProperty extends Exception {

        MissingProperty(String key) {
            super(key);
        }
    }
}
