package at.hsol.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import java.util.jar.JarEntry;
import java.util.jar.JarOutputStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Installing and removing the files of plugins (plugin spec, 4.3). */
class PluginFilesTest {

    @TempDir
    Path plugins;
    @TempDir
    Path downloads;

    /** A JAR with {@code entries}, by name. */
    private Path jar(String name, Map<String, String> entries) throws IOException {
        Path jar = downloads.resolve(name);
        try (OutputStream out = Files.newOutputStream(jar); JarOutputStream zip = new JarOutputStream(out)) {
            for (Map.Entry<String, String> entry : entries.entrySet()) {
                zip.putNextEntry(new JarEntry(entry.getKey()));
                zip.write(entry.getValue().getBytes(StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return jar;
    }

    @Test
    void theChecksumIsSha256InHex() throws IOException {
        Path file = Files.writeString(downloads.resolve("abc.txt"), "abc");

        String checksum = PluginFiles.checksum(file);

        assertEquals("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad", checksum);
        assertTrue(PluginFiles.sameChecksum(checksum,
                "  BA7816BF8F01CFEA414140DE5DAE2223B00361A396177A9CB410FF61F20015AD\n"));
        assertFalse(PluginFiles.sameChecksum(checksum, "ba78"));
    }

    @Test
    void aPluginIsInstalledWithItsLibrariesBesideIt() throws IOException {
        Path jar = jar("words-1.0.jar", Map.of("a.txt", "a", "META-INF/lib/library-2.1.jar", "library",
                "META-INF/lib/../escape.jar", "never", "META-INF/lib/sub/deep.jar", "never"));

        Path folder = PluginFiles.install(plugins, "words", jar, null);

        assertEquals(plugins.resolve("words"), folder);
        assertTrue(Files.isRegularFile(folder.resolve("words-1.0.jar")));
        assertEquals("library", Files.readString(folder.resolve("lib/library-2.1.jar")));
        assertFalse(Files.exists(folder.resolve("escape.jar")));
        assertFalse(Files.exists(plugins.resolve("escape.jar")));
        assertFalse(Files.exists(folder.resolve("lib/sub")));
    }

    @Test
    void anUpdateReplacesTheFolderOfTheVersionBefore() throws IOException {
        PluginFiles.install(plugins, "words", jar("words-1.0.jar", Map.of("META-INF/lib/old.jar", "old")), null);
        Files.createDirectories(plugins.resolve("by-hand"));
        Files.writeString(plugins.resolve("by-hand/words-0.9.jar"), "old");

        PluginFiles.install(plugins, "words", jar("words-2.0.jar", Map.of("a.txt", "a")), plugins.resolve("by-hand"));

        assertTrue(Files.exists(plugins.resolve("words/words-2.0.jar")));
        assertFalse(Files.exists(plugins.resolve("words/words-1.0.jar")));
        assertFalse(Files.exists(plugins.resolve("words/lib")));
        assertFalse(Files.exists(plugins.resolve("by-hand")));
        try (var children = Files.list(plugins)) {
            assertEquals(1, children.count()); // no hidden folder is left
        }
    }

    @Test
    void deletingTakesEverythingInside() throws IOException {
        Path folder = Files.createDirectories(plugins.resolve("words/lib"));
        Files.writeString(folder.resolve("a.jar"), "a");

        PluginFiles.deleteAll(plugins.resolve("words"));
        PluginFiles.deleteAll(plugins.resolve("missing"));

        assertFalse(Files.exists(plugins.resolve("words")));
    }
}
