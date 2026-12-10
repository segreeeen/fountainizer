package at.hsol.fountainizer.ui.editorui.plugin;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Enumeration;
import java.util.HexFormat;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;

/**
 * The files of installed plugins (plugin spec, 4.3): a folder {@code plugins/<id>/} with the plugin's JAR and beside
 * it {@code lib/} with the libraries from the JAR's {@code META-INF/lib/}. A plugin is installed into a hidden folder
 * first and then put in place, so that a failed installation leaves the one before as it was.
 */
final class PluginFiles {

    private static final String LIBRARIES = "META-INF/lib/";

    private PluginFiles() {
    }

    /** The SHA-256 checksum of {@code file}, in lower-case hex digits, as authors publish it. */
    static String checksum(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] buffer = new byte[64 * 1024];
            for (int read = in.read(buffer); read >= 0; read = in.read(buffer)) {
                digest.update(buffer, 0, read);
            }
            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    /** Whether {@code given} is {@code checksum}, whatever the case of its letters and the spaces around it. */
    static boolean sameChecksum(String checksum, String given) {
        return checksum.equalsIgnoreCase(given.strip());
    }

    /**
     * Installs the plugin in {@code jar} as {@code directory/<id>/}, in place of the plugin in {@code replaced} if
     * there is one: an older version, maybe in a folder of another name.
     *
     * @return the plugin's folder
     */
    static Path install(Path directory, String id, Path jar, Path replaced) throws IOException {
        Path target = directory.resolve(id);
        Path fresh = directory.resolve("." + id + ".new");
        deleteAll(fresh);
        Files.createDirectories(fresh);
        Files.copy(jar, fresh.resolve(jar.getFileName()));
        unpackLibraries(jar, fresh.resolve("lib"));
        Path old = directory.resolve("." + id + ".old");
        deleteAll(old);
        if (replaced != null && Files.exists(replaced)) {
            Files.move(replaced, old);
        }
        if (Files.exists(target)) {
            Files.move(target, directory.resolve("." + id + ".other")); // the same id in another folder before
            deleteAll(directory.resolve("." + id + ".other"));
        }
        Files.move(fresh, target, StandardCopyOption.ATOMIC_MOVE);
        deleteAll(old);
        return target;
    }

    /** The JARs in {@code META-INF/lib/} of {@code jar}, into {@code libraries}; nothing if it has none. */
    private static void unpackLibraries(Path jar, Path libraries) throws IOException {
        try (JarFile file = new JarFile(jar.toFile())) {
            Enumeration<JarEntry> entries = file.entries();
            while (entries.hasMoreElements()) {
                JarEntry entry = entries.nextElement();
                String name = entry.getName();
                if (entry.isDirectory() || !name.startsWith(LIBRARIES) || !name.endsWith(".jar")) {
                    continue;
                }
                String fileName = name.substring(LIBRARIES.length());
                if (fileName.contains("/") || fileName.contains("\\") || fileName.startsWith(".")) {
                    continue; // only files directly in META-INF/lib/, and none that could lead elsewhere
                }
                Files.createDirectories(libraries);
                try (InputStream in = file.getInputStream(entry)) {
                    Files.copy(in, libraries.resolve(fileName));
                }
            }
        }
    }

    /** Deletes {@code path} with everything in it; nothing if it is not there. */
    static void deleteAll(Path path) throws IOException {
        if (!Files.exists(path)) {
            return;
        }
        Files.walkFileTree(path, new SimpleFileVisitor<>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attributes) throws IOException {
                Files.delete(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path directory, IOException e) throws IOException {
                if (e != null) {
                    throw e;
                }
                Files.delete(directory);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** {@link #deleteAll} for a lambda that may not throw. */
    static void deleteAllUnchecked(Path path) {
        try {
            deleteAll(path);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }
}
