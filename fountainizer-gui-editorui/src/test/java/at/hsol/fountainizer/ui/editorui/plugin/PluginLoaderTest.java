package at.hsol.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * Loading plugins (plugin spec, 5.1, 6.3, 6.5): each test builds plugin JARs in a folder, as the management will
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
        String module = "test." + id.replace('-', '.');
        Path sources = work.resolve(id + "-src");
        Path classes = work.resolve(id + "-classes");
        Path type = sources.resolve(module.replace('.', '/')).resolve("TestPlugin.java");
        Files.createDirectories(type.getParent());
        Files.writeString(type, "package " + module + ";\n"
                + "public final class TestPlugin implements at.hsol.fountainizer.plugin.Plugin {\n"
                + "    @Override public void start(at.hsol.fountainizer.plugin.PluginContext context) { }\n"
                + "}\n");
        Files.writeString(sources.resolve("module-info.java"), "module " + module + " {\n"
                + "    requires fountainizer.plugin.api;\n" + requires
                + (provides ? "    provides at.hsol.fountainizer.plugin.Plugin with " + module + ".TestPlugin;\n" : "")
                + "}\n");
        compile(sources, classes);
        Files.writeString(classes.resolve("META-INF/fountainizer-plugin.properties"),
                PROPERTIES.formatted(id, "Test " + id, api));
        Path folder = Files.createDirectories(plugins.resolve(id));
        jar(classes, folder.resolve(id + ".jar"));
    }

    private void plugin(String id) throws IOException {
        plugin(id, "", true, "1.0");
    }

    private static void compile(Path sources, Path classes) throws IOException {
        Files.createDirectories(classes.resolve("META-INF"));
        List<String> arguments = new ArrayList<>(List.of("-d", classes.toString(),
                "--module-path", System.getProperty("jdk.module.path")));
        try (Stream<Path> files = Files.walk(sources)) {
            files.filter(file -> file.toString().endsWith(".java")).forEach(file -> arguments.add(file.toString()));
        }
        // javac of the JDK that runs the tests, as a process: the editor's module does not read java.compiler
        arguments.addFirst(Path.of(System.getProperty("java.home"), "bin", "javac").toString());
        Process javac = new ProcessBuilder(arguments).redirectErrorStream(true).start();
        String output = new String(javac.getInputStream().readAllBytes());
        try {
            assertEquals(0, javac.waitFor(), output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    private static void jar(Path classes, Path jar) throws IOException {
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream zip = new JarOutputStream(out);
             Stream<Path> files = Files.walk(classes)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                zip.putNextEntry(new JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                zip.write(Files.readAllBytes(file));
                zip.closeEntry();
            }
        }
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
        plugin("fx", "    requires javafx.controls;\n", true, "1.0");

        PluginLoader.Rejected refused = rejected(load(Map.of()).getFirst());
        assertTrue(refused.reason().contains("javafx.controls"), refused.reason());

        assertInstanceOf(PluginLoader.Loaded.class, load(Map.of("fx", Set.of("javafx"))).getFirst());
    }

    @Test
    void theEditorsOwnModulesNever() throws IOException {
        plugin("inside", "    requires fountainizer.gui.editorui;\n", true, "1.0");

        PluginLoader.Rejected refused = rejected(load(Map.of("inside", Set.of("javafx"))).getFirst());

        assertTrue(refused.reason().contains("fountainizer.gui.editorui"), refused.reason());
    }

    @Test
    void anotherMajorVersionOfTheApiIsNotLoaded() throws IOException {
        plugin("future", "", true, "2.0");

        PluginLoader.Rejected refused = rejected(load(Map.of()).getFirst());

        assertTrue(refused.reason().contains("2.0"), refused.reason());
    }

    @Test
    void aModuleWithoutAPluginIsNotLoaded() throws IOException {
        plugin("empty", "", false, "1.0");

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
    void aPluginThatIsSwitchedOffIsLeftOut() throws IOException {
        plugin("words");
        plugin("other");

        List<PluginLoader.Result> results = loader.loadAll(plugins, id -> !id.equals("words"), id -> Set.of());

        assertEquals(1, results.size());
        assertEquals("other", assertInstanceOf(PluginLoader.Loaded.class, results.getFirst()).info().id());
    }

    @Test
    void withoutTheFolderThereAreNoPlugins() {
        assertEquals(List.of(), loader.loadAll(plugins.resolve("missing"), id -> true, id -> Set.of()));
    }
}
