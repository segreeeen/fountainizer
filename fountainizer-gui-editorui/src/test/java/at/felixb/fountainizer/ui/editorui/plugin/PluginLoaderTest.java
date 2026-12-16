package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loading plugins: each test builds plugin JARs in a folder, as the management will
 * install them, compiled here against the modules the editor runs with.
 */
class PluginLoaderTest {

    private static final String PROPERTIES = "id=%s\nname=%s\nversion=1.0\napi=%s\n";

    @TempDir
    Path plugins;
    @TempDir
    Path work;

    private final PluginLoader loader = new PluginLoader(ModuleLayer.boot());

    /** Builds a plugin into {@code plugins/<id>/}; {@code requires} are extra lines of its module-info. */
    private void plugin(String id, String requires, boolean provides, String api) throws IOException {
        TestPlugins.Recipe recipe = new TestPlugins.Recipe(id, "1.0", api, "", requires, provides);
        TestPlugins.build(recipe, work, plugins.resolve(id).resolve(id + ".jar"));
    }

    private void plugin(String id) throws IOException {
        plugin(id, "", true, PluginLoader.API_VERSION);
    }

    private static void jar(Path classes, Path jar) throws IOException {
        TestPlugins.jar(classes, jar);
    }

    private List<PluginLoader.Result> load(Map<String, Set<String>> granted) {
        return loader.loadAll(plugins, id -> true, id -> granted.getOrDefault(id, Set.of()));
    }

    private PluginLoader.Rejected rejected(PluginLoader.Result result) {
        return assertInstanceOf(PluginLoader.Rejected.class, result);
    }

    @Test
    void aPluginIsLoadedIntoALayerOfItsOwn() throws IOException {
        plugin("words");

        PluginLoader.Loaded loaded = assertInstanceOf(PluginLoader.Loaded.class, load(Map.of()).getFirst());

        assertEquals("words", loaded.info().id());
        assertEquals("Test words", loaded.info().name());
        Module module = loaded.plugin().type().getModule();
        assertEquals("test.words", module.getName());
        assertTrue(module.getLayer() != ModuleLayer.boot());
    }

    @Test
    void javaFxOnlyWithThePermission() throws IOException {
        plugin("fx", "    requires javafx.controls;\n", true, PluginLoader.API_VERSION);

        PluginLoader.Rejected refused = rejected(load(Map.of()).getFirst());
        assertTrue(refused.reason().contains("javafx.controls"), refused.reason());

        assertInstanceOf(PluginLoader.Loaded.class, load(Map.of("fx", Set.of("javafx"))).getFirst());
    }

    @Test
    void theEditorsOwnModulesNever() throws IOException {
        plugin("inside", "    requires fountainizer.gui.editorui;\n", true, PluginLoader.API_VERSION);

        PluginLoader.Rejected refused = rejected(load(Map.of("inside", Set.of("javafx"))).getFirst());

        assertTrue(refused.reason().contains("fountainizer.gui.editorui"), refused.reason());
    }

    @Test
    void anotherMajorVersionOfTheApiIsNotLoaded() throws IOException {
        plugin("future", "", true, "3.0");

        PluginLoader.Rejected refused = rejected(load(Map.of()).getFirst());

        assertTrue(refused.reason().contains("3.0"), refused.reason());
    }

    @Test
    void aPluginForTheFirstApiIsNotLoaded() throws IOException {
        plugin("old", "", true, "1.0");

        PluginLoader.Rejected refused = rejected(load(Map.of()).getFirst());

        assertTrue(refused.reason().contains("1.0"), refused.reason());
    }

    @Test
    void aModuleWithoutAPluginIsNotLoaded() throws IOException {
        plugin("empty", "", false, PluginLoader.API_VERSION);

        rejected(load(Map.of()).getFirst());
    }

    @Test
    void aJarWithoutPropertiesIsNotLoaded() throws IOException {
        Path folder = Files.createDirectories(plugins.resolve("bare"));
        Path classes = Files.createDirectories(work.resolve("bare"));
        Files.writeString(classes.resolve("readme.txt"), "no plugin");
        jar(classes, folder.resolve("bare.jar"));

        PluginLoader.Rejected refused = rejected(load(Map.of()).getFirst());

        assertEquals("bare", refused.name()); // the folder: the plugin has no name
    }

    @Test
    void aPluginThatIsSwitchedOffIsNotLoaded() throws IOException {
        plugin("words");
        plugin("other");

        List<PluginLoader.Result> results = loader.loadAll(plugins, id -> !id.equals("words"), id -> Set.of());

        assertEquals("other", assertInstanceOf(PluginLoader.Loaded.class, results.get(0)).info().id());
        assertEquals("words", assertInstanceOf(PluginLoader.SwitchedOff.class, results.get(1)).info().id());
    }

    @Test
    void anIdThatCouldLeadOutOfItsFolderIsRefused() throws IOException {
        plugin("evil");
        Path jar = plugins.resolve("evil/evil.jar");
        rewriteProperties(jar, PROPERTIES.formatted("../evil", "Evil", PluginLoader.API_VERSION));

        PluginLoader.NotAPlugin refused = assertThrows(
                PluginLoader.NotAPlugin.class, () -> PluginLoader.info(jar));

        assertTrue(refused.getMessage().contains("../evil"), refused.getMessage());
    }

    @Test
    void beforeInstallingAJarIsCheckedWithThePermissionsItAsksFor() throws IOException, PluginLoader.NotAPlugin {
        plugin("fx", "    requires javafx.controls;\n", true, PluginLoader.API_VERSION);
        Path jar = plugins.resolve("fx/fx.jar");

        assertThrows(PluginLoader.NotAPlugin.class,
                () -> loader.inspect(jar, Set.of()));
        assertEquals("fx", loader.inspect(jar, Set.of("javafx")).id());
    }

    /** Replaces the properties in {@code jar}, as a JAR made by hand could have them. */
    private void rewriteProperties(Path jar, String properties) throws IOException {
        Path classes = work.resolve("rewrite");
        try (JarFile file = new JarFile(jar.toFile())) {
            for (JarEntry entry : Collections.list(file.entries())) {
                Path target = classes.resolve(entry.getName());
                if (!entry.isDirectory()) {
                    Files.createDirectories(target.getParent());
                    Files.write(target, file.getInputStream(entry).readAllBytes());
                }
            }
        }
        Files.writeString(classes.resolve("META-INF/fountainizer-plugin.properties"), properties);
        jar(classes, jar);
    }

    @Test
    void withoutTheFolderThereAreNoPlugins() {
        assertEquals(List.of(), loader.loadAll(plugins.resolve("missing"), id -> true, id -> Set.of()));
    }
}
