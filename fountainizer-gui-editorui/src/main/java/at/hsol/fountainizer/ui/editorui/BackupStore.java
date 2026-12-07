package at.hsol.fountainizer.ui.editorui;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.NoSuchFileException;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.ZoneOffset;
import java.time.format.DateTimeFormatter;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * Backups on disk, one folder per script:
 * <pre>
 * backups/
 *   f-3a9c…/                  a script with a file: the name comes from its path, so it is found again later
 *     info.properties         the path of the file (none for a script without one)
 *     current.fountain        the newest backup, overwritten every few seconds
 *     versions/
 *       20261207-143005-120.fountain          kept versions, named by the time they were kept (UTC)
 *       20261207-142001-005-opened.fountain   the text of the file when it was opened
 *       20261207-131553-000-unsaved.fountain  changes that were never saved, from an earlier session
 *   u-1f0e…/                  a script that was never saved: a random name
 * </pre>
 * Only file access, no JavaFX: slow on a network drive, so use it in the background, from one thread.
 */
final class BackupStore {

    /** Why a version was kept. */
    enum Kind {
        /** After a number of edits. */
        EDITS(""),
        /** The text of the file when it was opened. */
        OPENED("-opened"),
        /** The newest backup from an earlier session, with changes that were never saved. */
        UNSAVED("-unsaved");

        private final String suffix;

        Kind(String suffix) {
            this.suffix = suffix;
        }
    }

    /**
     * Changes to a file that were never saved: the newest backup, when it differs from the file.
     *
     * @param lastEdited when the backup was written, the last time somebody typed
     */
    record UnsavedChanges(Instant lastEdited, String text) {
    }

    /** One kept version of a script. */
    record Version(Instant time, Kind kind, Path file) {
    }

    private static final String FILE_PREFIX = "f-";
    private static final String UNNAMED_PREFIX = "u-";
    private static final String INFO = "info.properties";
    private static final String PATH = "path";
    private static final String CURRENT = "current.fountain";
    private static final String VERSIONS = "versions";
    private static final String EXTENSION = ".fountain";
    private static final DateTimeFormatter VERSION_NAME =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private final Path directory;

    BackupStore(Path directory) {
        this.directory = directory;
    }

    // ---- Keys: the folder of a script ----

    /** The folder for a file; the same every time the file is opened. */
    static String keyFor(Path file) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(
                    file.toAbsolutePath().normalize().toString().getBytes(StandardCharsets.UTF_8));
            return FILE_PREFIX + HexFormat.of().formatHex(hash, 0, 12);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    /** A new folder for a script that was never saved. */
    static String newUnnamedKey() {
        return UNNAMED_PREFIX + UUID.randomUUID();
    }

    // ---- Writing ----

    /** Overwrites the newest backup. {@code file} is the file of the script, null if it has none. */
    void writeCurrent(String key, String text, Path file) {
        try {
            Path folder = Files.createDirectories(directory.resolve(key));
            writeAtomically(folder.resolve(CURRENT), text);
            if (file != null && !Files.exists(folder.resolve(INFO))) {
                writeInfo(folder, file);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * Keeps {@code text} as a version from {@code time} (to the millisecond). If a version with the same text is
     * already kept, that one is returned instead: opening the same file again and again keeps it only once.
     */
    Version keepVersion(String key, String text, Instant time, Kind kind) {
        byte[] bytes = text.getBytes(StandardCharsets.UTF_8);
        Optional<Version> sameText = versions(key).stream().filter(version -> hasText(version, bytes)).findFirst();
        if (sameText.isPresent()) {
            return sameText.get();
        }
        try {
            Path versions = Files.createDirectories(directory.resolve(key).resolve(VERSIONS));
            Path file = versions.resolve(VERSION_NAME.format(time) + kind.suffix + EXTENSION);
            writeAtomically(file, text);
            return new Version(time.truncatedTo(ChronoUnit.MILLIS), kind, file);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A file is opened again: if its newest backup differs from the file (changes that were never saved), that
     * backup is kept as a version, from the time it was written. Otherwise the next backup would overwrite it.
     *
     * @return the unsaved changes, if there are any
     */
    Optional<UnsavedChanges> keepUnsavedChanges(String key, String fileText) {
        Path current = directory.resolve(key).resolve(CURRENT);
        if (!Files.exists(current)) {
            return Optional.empty();
        }
        try {
            String backup = read(current);
            if (backup.equals(fileText)) {
                return Optional.empty();
            }
            // the time of the backup, not of the version: the same text may have been kept long before
            Instant lastEdited = Files.getLastModifiedTime(current).toInstant();
            keepVersion(key, backup, lastEdited, Kind.UNSAVED);
            return Optional.of(new UnsavedChanges(lastEdited, backup));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * A script got a file (saved for the first time, or saved under another name): its backups go to the folder of
     * the file. Versions already there stay; the newest backup is the one of {@code from}.
     */
    void move(String from, String to, Path file) {
        Path source = directory.resolve(from);
        Path target = directory.resolve(to);
        try {
            Files.createDirectories(target.resolve(VERSIONS));
            writeInfo(target, file);
            if (!Files.isDirectory(source)) {
                return;
            }
            for (Path version : list(source.resolve(VERSIONS))) {
                Files.move(version, target.resolve(VERSIONS).resolve(version.getFileName()),
                        StandardCopyOption.REPLACE_EXISTING);
            }
            if (Files.exists(source.resolve(CURRENT))) {
                Files.move(source.resolve(CURRENT), target.resolve(CURRENT), StandardCopyOption.REPLACE_EXISTING);
            }
            deleteFolder(source);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    // ---- Reading ----

    /** The kept versions of a script, the newest first. */
    List<Version> versions(String key) {
        List<Version> versions = new ArrayList<>();
        for (Path file : list(directory.resolve(key).resolve(VERSIONS))) {
            version(file).ifPresent(versions::add);
        }
        versions.sort(Comparator.comparing(Version::time).reversed());
        return versions;
    }

    /** The newest backup of a script, if there is one. */
    Optional<String> current(String key) {
        Path current = directory.resolve(key).resolve(CURRENT);
        return Files.exists(current) ? Optional.of(read(current)) : Optional.empty();
    }

    String read(Version version) {
        return read(version.file());
    }

    // ---- Cleaning up ----

    /**
     * Deletes versions kept before {@code limit}, and the whole folder of a script whose newest backup is older
     * (a closed script nobody touched since). {@code keep} lists folders that stay anyway: open scripts.
     */
    void deleteOlderThan(Instant limit, List<String> keep) {
        for (Path folder : list(directory)) {
            if (!Files.isDirectory(folder) || keep.contains(folder.getFileName().toString())) {
                continue;
            }
            try {
                for (Version version : versions(folder.getFileName().toString())) {
                    if (version.time().isBefore(limit)) {
                        Files.deleteIfExists(version.file());
                    }
                }
                Path current = folder.resolve(CURRENT);
                boolean currentIsOld = !Files.exists(current)
                        || Files.getLastModifiedTime(current).toInstant().isBefore(limit);
                if (currentIsOld && list(folder.resolve(VERSIONS)).isEmpty()) {
                    deleteFolder(folder);
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            }
        }
    }

    // ---- Helpers ----

    /** The version a file in the versions folder is, read from its name; none for other files. */
    private static Optional<Version> version(Path file) {
        String name = file.getFileName().toString();
        if (!name.endsWith(EXTENSION)) {
            return Optional.empty();
        }
        String time = name.substring(0, name.length() - EXTENSION.length());
        Kind kind = Kind.EDITS;
        for (Kind candidate : Kind.values()) {
            if (!candidate.suffix.isEmpty() && time.endsWith(candidate.suffix)) {
                kind = candidate;
                time = time.substring(0, time.length() - candidate.suffix.length());
            }
        }
        try {
            return Optional.of(new Version(Instant.from(VERSION_NAME.parse(time)), kind, file));
        } catch (RuntimeException e) {
            return Optional.empty(); // not ours
        }
    }

    /** Writes a new file and only then replaces the old one: a crash never leaves half a backup. */
    private static boolean hasText(Version version, byte[] text) {
        try {
            return Files.size(version.file()) == text.length // cheap check first, the versions are whole scripts
                    && Arrays.equals(Files.readAllBytes(version.file()), text);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void writeAtomically(Path file, String text) throws IOException {
        Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temporary, text, StandardCharsets.UTF_8);
        Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
    }

    private static void writeInfo(Path folder, Path file) throws IOException {
        Properties info = new Properties();
        info.setProperty(PATH, file.toAbsolutePath().normalize().toString());
        try (Writer writer = Files.newBufferedWriter(folder.resolve(INFO), StandardCharsets.UTF_8)) {
            info.store(writer, "The file of these backups");
        }
    }

    private static String read(Path file) {
        try {
            return Files.readString(file, StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static List<Path> list(Path folder) {
        if (!Files.isDirectory(folder)) {
            return List.of();
        }
        try (DirectoryStream<Path> entries = Files.newDirectoryStream(folder)) {
            List<Path> paths = new ArrayList<>();
            entries.forEach(paths::add);
            return paths;
        } catch (NoSuchFileException e) {
            return List.of();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private static void deleteFolder(Path folder) throws IOException {
        try (Stream<Path> paths = Files.walk(folder)) {
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) {
                Files.deleteIfExists(path);
            }
        }
    }
}
