package at.felixb.fountainizer.ui.editorui.plugin;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Builds small plugin JARs for tests, compiled against the modules the editor runs with. */
final class TestPlugins {

    private TestPlugins() {
    }

    /** How a test plugin is made: what its module-info requires besides the plugin API, and what it says. */
    record Recipe(String id, String version, String api, String permissions, String requires, boolean provides) {

        static Recipe of(String id) {
            return new Recipe(id, "1.0", PluginLoader.API_VERSION, "", "", true);
        }

        Recipe withVersion(String newVersion) {
            return new Recipe(id, newVersion, api, permissions, requires, provides);
        }

        Recipe withApi(String newApi) {
            return new Recipe(id, version, newApi, permissions, requires, provides);
        }

        Recipe withPermissions(String newPermissions) {
            return new Recipe(id, version, api, newPermissions, requires, provides);
        }

        Recipe requiring(String module) {
            return new Recipe(id, version, api, permissions, requires + "    requires " + module + ";\n", provides);
        }

        Recipe withoutPlugin() {
            return new Recipe(id, version, api, permissions, requires, false);
        }
    }

    /**
     * Builds the plugin as {@code jar}.
     *
     * @param work a folder for the sources and classes
     */
    static Path build(Recipe recipe, Path work, Path jar) throws IOException {
        String module = "test." + recipe.id().replace('-', '.');
        Path sources = Files.createTempDirectory(work, recipe.id() + "-src");
        Path classes = Files.createTempDirectory(work, recipe.id() + "-classes");
        Path type = sources.resolve(module.replace('.', '/')).resolve("TestPlugin.java");
        Files.createDirectories(type.getParent());
        Files.writeString(type, "package " + module + ";\n"
                + "public final class TestPlugin implements at.felixb.fountainizer.plugin.Plugin {\n"
                + "    @Override public void start(at.felixb.fountainizer.plugin.PluginContext context) { }\n"
                + "}\n");
        Files.writeString(sources.resolve("module-info.java"), "module " + module + " {\n"
                + "    requires fountainizer.plugin.api;\n" + recipe.requires()
                + (recipe.provides() ? "    provides at.felixb.fountainizer.plugin.Plugin with " + module
                + ".TestPlugin;\n" : "")
                + "}\n");
        compile(sources, classes);
        Files.writeString(classes.resolve("META-INF/fountainizer-plugin.properties"),
                "id=" + recipe.id() + "\nname=Test " + recipe.id() + "\nversion=" + recipe.version()
                        + "\napi=" + recipe.api() + "\npermissions=" + recipe.permissions() + "\n");
        Files.createDirectories(jar.getParent());
        jar(classes, jar);
        return jar;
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

    /** Packs everything in {@code classes} into {@code jar}. */
    static void jar(Path classes, Path jar) throws IOException {
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream zip = new JarOutputStream(out);
             Stream<Path> files = Files.walk(classes)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                zip.putNextEntry(new JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                zip.write(Files.readAllBytes(file));
                zip.closeEntry();
            }
        }
    }
}
