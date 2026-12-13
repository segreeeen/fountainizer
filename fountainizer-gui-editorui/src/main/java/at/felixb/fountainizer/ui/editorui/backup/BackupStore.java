package at.felixb.fountainizer.ui.editorui.backup;

import at.felixb.fountainizer.ui.editorui.backup.Backups;
import at.felixb.fountainizer.ui.editorui.common.ScriptFiles;

import java.io.IOException;
import java.io.Reader;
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
import java.util.Collection;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.regex.Pattern;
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
public final class BackupStore {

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
    public record UnsavedChanges(Instant lastEdited, String text) {
    }

    /**
     * A script that is not open and whose newest backup holds changes that are in no file: one that was never
     * saved, or a file closed without saving.
     *
     * @param file its file, null for a script that was never saved
     */
    public record UnsavedScript(String key, Path file, Instant lastEdited, String text) {
    }

    /** One kept version of a script. */
    record Version(Instant time, Kind kind, Path file) {
    }

    private static final String FILE_PREFIX = "f-";
    /** How much of the hash of its path names the folder of a file: 12 bytes, 24 hex digits, unique enough. */
    private static final int KEY_BYTES = 12;
    private static final String UNNAMED_PREFIX = "u-";
    private static final String SOURCE_PREFIX = "s-";
    private static final String INFO = "info.properties";
    private static final String PATH = "path";
    private static final String CURRENT = "current.fountain";
    private static final String VERSIONS = "versions";
    private static final String EXTENSION = ".fountain";
    private static final Pattern KEY = Pattern.compile("[fs]-\\p{XDigit}{24}|u-[\\p{XDigit}-]{36}");
    private static final DateTimeFormatter VERSION_NAME =
            DateTimeFormatter.ofPattern("yyyyMMdd-HHmmss-SSS").withZone(ZoneOffset.UTC);

    private final Path directory;

    BackupStore(Path directory) {
        this.directory = directory;
    }

    // ---- Keys: the folder of a script ----

    /** The folder for a file; the same every time the file is opened. */
    public static String keyFor(Path file) {
        return FILE_PREFIX + hash(file.toAbsolutePath().normalize().toString());
    }

    /** The folder for a script of a plugin's source; the same every time the source is opened. */
    public static String keyFor(String pluginId, String sourceKey) {
        return SOURCE_PREFIX + hash(pluginId + "\n" + sourceKey);
    }

    private static String hash(String text) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(text.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash, 0, KEY_BYTES);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("Every Java has SHA-256", e);
        }
    }

    /** A new folder for a script that was never saved. */
    public static String newUnnamedKey() {
        return UNNAMED_PREFIX + UUID.randomUUID();
    }

    /** Whether {@code key} is one this class makes; anything else must not become a folder name. */
    static boolean isKey(String key) {
        return KEY.matcher(key).matches();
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
        return versions(key).stream().filter(version -> hasText(version, bytes)).findFirst()
                .orElseGet(() -> newVersion(key, text, time, kind));
    }

    private Version newVersion(String key, String text, Instant time, Kind kind) {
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
            for (Path version : list(source.resolve(VERSIONS))) { // a loop: moving throws IOException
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

    /**
     * Puts unsaved changes aside: a script that was never saved is deleted with all its backups; for a file they
     * stay as a version, but are no longer offered when it is opened.
     */
    void discard(UnsavedScript script) {
        Path folder = directory.resolve(script.key());
        try {
            if (script.file() == null) {
                deleteFolder(folder);
            } else {
                keepVersion(script.key(), script.text(), script.lastEdited(), Kind.UNSAVED);
                Files.deleteIfExists(folder.resolve(CURRENT));
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /**
     * The backups go to another folder: every script's folder in {@code from} is moved to {@code to}, where
     * folders of the same script are merged (the newer newest backup wins). Other things in {@code from} stay, and
     * {@code from} itself is deleted if nothing is left in it.
     */
    static void moveAll(Path from, Path to) {
        try {
            Files.createDirectories(to);
            for (Path folder : list(from)) { // a loop: moving throws IOException
                if (isKey(folder.getFileName().toString()) && Files.isDirectory(folder)) {
                    moveFolder(folder, to.resolve(folder.getFileName().toString()));
                }
            }
            if (Files.isDirectory(from) && list(from).isEmpty()) {
                Files.delete(from);
            }
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Copies file by file (the target may be on another drive), then deletes the source. */
    private static void moveFolder(Path source, Path target) throws IOException {
        try (Stream<Path> paths = Files.walk(source)) {
            for (Path path : paths.toList()) { // a loop: copying throws IOException
                Path copy = target.resolve(source.relativize(path).toString());
                if (Files.isDirectory(path)) {
                    Files.createDirectories(copy);
                } else if (!Files.exists(copy) || isNewer(path, copy)) {
                    Files.copy(path, copy, StandardCopyOption.REPLACE_EXISTING,
                            StandardCopyOption.COPY_ATTRIBUTES); // the time of a backup tells when it was written
                }
            }
        }
        deleteFolder(source);
    }

    private static boolean isNewer(Path file, Path other) throws IOException {
        return Files.getLastModifiedTime(file).compareTo(Files.getLastModifiedTime(other)) > 0;
    }

    // ---- Reading ----

    /** The scripts with changes in no file, newest first; {@code open} are the keys of the open scripts. */
    List<UnsavedScript> unsavedScripts(Collection<String> open) {
        return list(directory).stream()
                .filter(folder -> isKey(key(folder)) && !open.contains(key(folder))
                        && Files.exists(folder.resolve(CURRENT)))
                .flatMap(folder -> unsavedScript(key(folder), folder, folder.resolve(CURRENT)).stream())
                .sorted(Comparator.comparing(UnsavedScript::lastEdited).reversed())
                .toList();
    }

    private Optional<UnsavedScript> unsavedScript(String key, Path folder, Path current) {
        try {
            String text = read(current);
            Path file = fileOf(folder).orElse(null);
            boolean nothingLost = file == null ? text.isBlank() : isInFile(file, text);
            if (nothingLost) {
                return Optional.empty();
            }
            return Optional.of(new UnsavedScript(key, file, Files.getLastModifiedTime(current).toInstant(), text));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    /** Whether the file has exactly this text; a file that is gone or cannot be read does not. */
    private static boolean isInFile(Path file, String text) {
        try {
            return Files.exists(file) && ScriptFiles.read(file).equals(text);
        } catch (UncheckedIOException e) {
            return false;
        }
    }

    private static Optional<Path> fileOf(Path folder) throws IOException {
        Path info = folder.resolve(INFO);
        if (!Files.exists(info)) {
            return Optional.empty();
        }
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(info, StandardCharsets.UTF_8)) {
            properties.load(reader);
        }
        return Optional.ofNullable(properties.getProperty(PATH)).map(Path::of);
    }

    /** The kept versions of a script, the newest first. */
    List<Version> versions(String key) {
        return list(directory.resolve(key).resolve(VERSIONS)).stream()
                .flatMap(file -> version(file).stream())
                .sorted(Comparator.comparing(Version::time).reversed())
                .toList();
    }

    /** The newest backup of a script, if there is one. */
    Optional<String> current(String key) {
        Path current = directory.resolve(key).resolve(CURRENT);
        return Files.exists(current) ? Optional.of(read(current)) : Optional.empty();
    }

    /**
     * The text to show for a file in a restored session: the newest backup if it is newer than the
     * file, else the file. A backup that differs from the file is kept as a version either way.
     */
    String textToRestore(String key, String fileText, Instant fileModified) {
        return keepUnsavedChanges(key, fileText)
                .filter(unsaved -> unsaved.lastEdited().isAfter(fileModified))
                .map(UnsavedChanges::text)
                .orElse(fileText);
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
        for (Path folder : list(directory)) { // a loop: deleting throws IOException
            String key = folder.getFileName().toString();
            // only our folders: the backup folder may be one where the user keeps other things too
            if (!isKey(key) || !Files.isDirectory(folder) || keep.contains(key)) {
                continue;
            }
            try {
                for (Version version : versions(folder.getFileName().toString())) { // deleting throws IOException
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
        String withKind = name.substring(0, name.length() - EXTENSION.length());
        Kind kind = Stream.of(Kind.values())
                .filter(candidate -> !candidate.suffix.isEmpty() && withKind.endsWith(candidate.suffix))
                .findFirst().orElse(Kind.EDITS);
        String time = withKind.substring(0, withKind.length() - kind.suffix.length());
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

    /** The name of a script's folder: the key of the script. */
    private static String key(Path folder) {
        return folder.getFileName().toString();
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
            for (Path path : paths.sorted(Comparator.reverseOrder()).toList()) { // deleting throws IOException
                Files.deleteIfExists(path);
            }
        }
    }
}
