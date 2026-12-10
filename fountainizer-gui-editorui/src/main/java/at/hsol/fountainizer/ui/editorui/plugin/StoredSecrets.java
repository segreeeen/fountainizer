package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.settings.Secrets;

import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.io.UncheckedIOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.PosixFilePermissions;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;

/**
 * The secrets of one plugin (plugin spec, 8.8), in {@code secrets.properties} in its data folder. Where the file
 * system knows owners' rights (Linux, macOS), only the user may read and write the file (600); on Windows it lies in
 * the user's profile. Read when first used, written at once on every change, from any thread.
 */
final class StoredSecrets implements Secrets {

    private static final String FILE = "secrets.properties";

    private final Path folder;
    /** Null until first read. */
    private Properties secrets;

    /** @param folder the plugin's data folder; made when a secret is first kept */
    StoredSecrets(Path folder) {
        this.folder = folder;
    }

    @Override
    public synchronized Optional<String> get(String key) {
        return Optional.ofNullable(read().getProperty(Objects.requireNonNull(key)));
    }

    @Override
    public synchronized void set(String key, String value) {
        read().setProperty(Objects.requireNonNull(key), Objects.requireNonNull(value));
        write();
    }

    @Override
    public synchronized void remove(String key) {
        if (read().remove(Objects.requireNonNull(key)) != null) {
            write();
        }
    }

    private Properties read() {
        if (secrets == null) {
            secrets = new Properties();
            Path file = folder.resolve(FILE);
            if (Files.exists(file)) {
                try (InputStream in = Files.newInputStream(file)) {
                    secrets.load(in);
                } catch (IOException e) {
                    throw new UncheckedIOException("The secrets of the plugin cannot be read: " + file, e);
                }
            }
        }
        return secrets;
    }

    /** Writes all of them into a new file that only the user can read, and puts it in place of the old one. */
    private void write() {
        try {
            Files.createDirectories(folder);
            Path written = folder.resolve(FILE + ".new");
            Files.deleteIfExists(written);
            createReadableByUserOnly(written);
            try (OutputStream out = Files.newOutputStream(written)) {
                secrets.store(out, null);
            }
            Files.move(written, folder.resolve(FILE), StandardCopyOption.REPLACE_EXISTING,
                    StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException("The secrets of the plugin cannot be written in " + folder, e);
        }
    }

    /** An empty file that only the user may read and write, where the file system knows such rights. */
    private static void createReadableByUserOnly(Path file) throws IOException {
        if (file.getFileSystem().supportedFileAttributeViews().contains("posix")) {
            Files.createFile(file, PosixFilePermissions.asFileAttribute(PosixFilePermissions.fromString("rw-------")));
        } else {
            Files.createFile(file);
        }
    }
}
