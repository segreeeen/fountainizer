package at.hsol.fountainizer.gradle;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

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
import static org.junit.jupiter.api.Assertions.assertTrue;

/**
 * The check of a plugin JAR (plugin spec, 4.2). The plugins are compiled here against stand-ins: a module
 * {@code fountainizer.plugin.api} with the interface {@code Plugin}, and empty modules with the names of JavaFX, of
 * a module of the editor and of a library.
 */
class JarCheckTest {

    @TempDir
    Path work;

    /** The stand-ins, compiled: the module path of the plugins. */
    private Path modules;

    @BeforeEach
    void standIns() throws IOException {
        modules = Files.createDirectories(work.resolve("modules"));
        module("fountainizer.plugin.api", "at.hsol.fountainizer.plugin",
                "public interface Plugin { }", "exports at.hsol.fountainizer.plugin;");
        module("javafx.controls", "javafx.scene.control", "public class Label { }", "");
        module("fountainizer.gui.editorui", "at.hsol.fountainizer.ui.editorui", "public class EditorUi { }", "");
        module("org.example.library", "org.example.library", "public class Library { }", "");
    }

    /** Compiles a module with one type into {@code modules/<name>}. */
    private void module(String name, String pack, String type, String moduleBody) throws IOException {
        Path sources = Files.createDirectories(work.resolve("src-" + name).resolve(pack.replace('.', '/')));
        String typeName = type.split(" ")[2];
        Files.writeString(sources.resolve(typeName + ".java"), "package " + pack + ";\n" + type + "\n");
        Files.writeString(work.resolve("src-" + name).resolve("module-info.java"),
                "module " + name + " { " + moduleBody + " }\n");
        compile(work.resolve("src-" + name), modules.resolve(name));
    }

    /** A plugin JAR whose module-info has {@code body}, with the class {@code test.plugin.TestPlugin}. */
    private Path plugin(String body) throws IOException {
        Path sources = Files.createDirectories(work.resolve("src-plugin/test/plugin"));
        Files.writeString(sources.resolve("TestPlugin.java"), "package test.plugin;\n"
                + "public class TestPlugin implements at.hsol.fountainizer.plugin.Plugin { }\n");
        Files.writeString(work.resolve("src-plugin/module-info.java"), "module test.plugin {\n"
                + "    requires fountainizer.plugin.api;\n" + body + "}\n");
        Path classes = work.resolve("plugin-classes");
        compile(work.resolve("src-plugin"), classes);
        return jar(classes, work.resolve("plugin.jar"));
    }

    private static final String PROVIDES =
            "    provides at.hsol.fountainizer.plugin.Plugin with test.plugin.TestPlugin;\n";

    private void compile(Path sources, Path classes) throws IOException {
        List<String> command = new ArrayList<>(List.of(
                Path.of(System.getProperty("java.home"), "bin", "javac").toString(), "-d", classes.toString(),
                "--module-path", modules.toString()));
        try (Stream<Path> files = Files.walk(sources)) {
            files.filter(file -> file.toString().endsWith(".java")).forEach(file -> command.add(file.toString()));
        }
        Process javac = new ProcessBuilder(command).redirectErrorStream(true).start();
        String output = new String(javac.getInputStream().readAllBytes());
        try {
            assertEquals(0, javac.waitFor(), output);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException(e);
        }
    }

    private static Path jar(Path classes, Path jar) throws IOException {
        Files.deleteIfExists(jar);
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream zip = new JarOutputStream(out);
             Stream<Path> files = Files.walk(classes)) {
            for (Path file : files.filter(Files::isRegularFile).toList()) {
                zip.putNextEntry(new JarEntry(classes.relativize(file).toString().replace('\\', '/')));
                zip.write(Files.readAllBytes(file));
                zip.closeEntry();
            }
        }
        return jar;
    }

    private static List<String> check(Path jar, List<String> permissions, Path... libraries) throws IOException {
        return JarCheck.problems(jar, List.of(libraries), "at.example.test", permissions);
    }

    private static void assertProblem(List<String> problems, String part) {
        assertEquals(1, problems.size(), problems.toString());
        assertTrue(problems.get(0).contains(part), problems.get(0));
    }

    @Test
    void aGoodPluginHasNoProblems() throws IOException {
        assertEquals(List.of(), check(plugin(PROVIDES), List.of("network")));
    }

    @Test
    void itNeedsExactlyOnePlugin() throws IOException {
        assertProblem(check(plugin(""), List.of()), "exactly one");
    }

    @Test
    void javaFxOnlyWithThePermission() throws IOException {
        Path jar = plugin(PROVIDES + "    requires javafx.controls;\n");

        assertProblem(check(jar, List.of()), "javafx");
        assertEquals(List.of(), check(jar, List.of("javafx")));
    }

    @Test
    void theEditorsOwnModulesNever() throws IOException {
        Path jar = plugin(PROVIDES + "    requires fountainizer.gui.editorui;\n");

        assertProblem(check(jar, List.of("javafx")), "fountainizer.gui.editorui");
    }

    @Test
    void aLibraryMustComeAlong() throws IOException {
        Path jar = plugin(PROVIDES + "    requires org.example.library;\n");
        Path library = jar(modules.resolve("org.example.library"), work.resolve("library.jar"));

        assertProblem(check(jar, List.of()), "bundle");
        assertEquals(List.of(), check(jar, List.of(), library));
    }

    @Test
    void theIdAndThePermissionsAreChecked() throws IOException {
        Path jar = plugin(PROVIDES);

        assertProblem(JarCheck.problems(jar, List.of(), "At.Example", List.of()), "id");
        assertProblem(check(jar, List.of("netwrok")), "netwrok");
    }

    @Test
    void theApiMustNotBeInTheJar() throws IOException {
        Path classes = work.resolve("plugin-classes");
        plugin(PROVIDES);
        Files.createDirectories(classes.resolve("at/hsol/fountainizer/plugin"));
        Files.copy(modules.resolve("fountainizer.plugin.api/at/hsol/fountainizer/plugin/Plugin.class"),
                classes.resolve("at/hsol/fountainizer/plugin/Plugin.class"));

        assertProblem(check(jar(classes, work.resolve("plugin.jar")), List.of()), "compileOnly");
    }

    @Test
    void aJarWithoutModuleIsNoPlugin() throws IOException {
        Path classes = Files.createDirectories(work.resolve("plain"));
        Files.writeString(classes.resolve("readme.txt"), "no module");

        assertProblem(check(jar(classes, work.resolve("plain.jar")), List.of()), "module-info");
    }
}
