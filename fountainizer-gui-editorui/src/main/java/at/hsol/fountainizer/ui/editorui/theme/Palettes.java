package at.hsol.fountainizer.ui.editorui.theme;

import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import at.hsol.fountainizer.ui.editorui.theme.Palette;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.Reader;
import java.io.UncheckedIOException;
import java.io.Writer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.UUID;
import java.util.stream.Stream;

/**
 * The palettes there are (spec, 4.10): the built-in ones, and the user's own in {@code ~/.fountainizer/palettes/},
 * one file per palette. Which one is used is in the settings.
 */
public final class Palettes {

    /** The palette until one is chosen: the light colors the editor always had. */
    static final String DEFAULT = "paper";
    private static final String SELECTED_KEY = "appearance.palette";
    private static final String EXTENSION = ".properties";
    private static final String CUSTOM_PREFIX = "custom-";
    private static final System.Logger LOG = System.getLogger(Palettes.class.getName());
    /** Built-in palettes named in the language of the editor; the others have their name in palettes.properties. */
    private static final Map<String, MessageKey> TRANSLATED_NAMES = Map.of(DEFAULT, MessageKey.PALETTE_PAPER);
    private static final List<Palette> BUILT_IN = readBuiltIn();

    private final Path directory;

    public Palettes(Path directory) {
        this.directory = directory;
    }

    /** The palettes that come with the editor, light ones first. */
    public static List<Palette> builtIn() {
        return BUILT_IN;
    }

    /** The built-in palette with that id; none if there is none. */
    public static Optional<Palette> builtIn(String id) {
        return BUILT_IN.stream().filter(palette -> palette.id().equals(id)).findFirst();
    }

    /** The palette the editor starts with. */
    static Palette standard() {
        return builtIn(DEFAULT).orElseThrow();
    }

    private static List<Palette> readBuiltIn() {
        Properties properties = new Properties();
        try (InputStream in = Objects.requireNonNull(Palettes.class.getResourceAsStream("palettes.properties"),
                "palettes.properties is missing"); Reader reader = new InputStreamReader(in, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
        return Arrays.stream(properties.getProperty("order").split(","))
                .map(String::strip)
                .map(id -> Palette.fromProperties(id, properties, id + ".", true, null,
                        TRANSLATED_NAMES.containsKey(id) ? Messages.get(TRANSLATED_NAMES.get(id)) : null))
                .toList();
    }

    /** A new id for an own palette. */
    static String newId() {
        return CUSTOM_PREFIX + UUID.randomUUID();
    }

    /** The user's own palettes, by name. A file that cannot be read is left out. */
    public List<Palette> custom() {
        if (!Files.isDirectory(directory)) {
            return List.of();
        }
        List<Palette> palettes = new ArrayList<>();
        try (Stream<Path> files = Files.list(directory)) {
            files.filter(file -> isCustom(file.getFileName().toString()))
                    .flatMap(file -> read(file, id(file.getFileName().toString())).stream())
                    .forEach(palettes::add);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The palettes in " + directory + " could not be read", e);
        }
        palettes.sort(Comparator.comparing(Palette::name, String.CASE_INSENSITIVE_ORDER));
        return palettes;
    }

    private static Optional<Palette> read(Path file, String id) {
        Properties properties = new Properties();
        try (Reader reader = Files.newBufferedReader(file, StandardCharsets.UTF_8)) {
            properties.load(reader);
        } catch (IOException | IllegalArgumentException e) {
            LOG.log(System.Logger.Level.WARNING, "The palette " + file + " could not be read", e);
            return Optional.empty();
        }
        Palette template = builtIn(properties.getProperty("template", DEFAULT)).orElseGet(Palettes::standard);
        return Optional.of(Palette.fromProperties(id, properties, "", false, template, id));
    }

    /** Writes an own palette; replaces the file as a whole. */
    public void save(Palette palette) {
        if (palette.builtIn()) {
            throw new IllegalArgumentException("Built-in palettes are not saved: " + palette.id());
        }
        try {
            Files.createDirectories(directory);
            Path file = file(palette.id());
            Path temporary = file.resolveSibling(file.getFileName() + ".tmp");
            try (Writer writer = Files.newBufferedWriter(temporary, StandardCharsets.UTF_8)) {
                palette.toProperties().store(writer, "Fountainizer editor color palette");
            }
            Files.move(temporary, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    public void delete(String id) {
        try {
            Files.deleteIfExists(file(id));
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        }
    }

    private Path file(String id) {
        if (!id.startsWith(CUSTOM_PREFIX) || id.contains("/") || id.contains("\\")) {
            throw new IllegalArgumentException("Not the id of an own palette: " + id);
        }
        return directory.resolve(id + EXTENSION);
    }

    /** The palette chosen in the settings, among {@code all}; the default one if it is gone. */
    public static Palette selected(Path settings, List<Palette> all) {
        String id;
        try {
            id = SettingsFile.read(settings).getProperty(SELECTED_KEY, DEFAULT);
        } catch (IOException | IllegalArgumentException e) {
            id = DEFAULT;
        }
        String wanted = id;
        return all.stream().filter(palette -> palette.id().equals(wanted)).findFirst()
                .orElseGet(Palettes::standard);
    }

    public static void select(Path settings, String id) {
        SettingsFile.update(settings, Map.of(SELECTED_KEY, id));
    }

    /** Whether a file is one of the user's palettes, by its name. */
    private static boolean isCustom(String fileName) {
        return fileName.startsWith(CUSTOM_PREFIX) && fileName.endsWith(EXTENSION);
    }

    /** The id of a palette, from its file name. */
    private static String id(String fileName) {
        return fileName.substring(0, fileName.length() - EXTENSION.length());
    }
}
