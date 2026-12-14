package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.printer.html.HtmlOptions;
import at.felixb.fountainizer.printer.pdf.PdfOptions;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeSet;

/**
 * What an export writes: the formats, the options of the script and whether to open the files afterwards. Formats
 * and "open afterwards" are remembered for the next export, in {@code ~/.fountainizer/settings.properties}; what the
 * print contains comes from the script ({@link ScriptOptions}).
 *
 * @param pdf            write a PDF
 * @param html           write an HTML file
 * @param scriptOptions  what the print contains
 * @param openAfterwards open the written files
 * @param formats        the keys of the formats of plugins to write ({@link PluginFormat#key()}); also of formats
 *                       whose plugin is not there, so that they are chosen again once it is
 */
public record ExportSettings(boolean pdf, boolean html, ScriptOptions scriptOptions, boolean openAfterwards,
                             Set<String> formats) {

    private static final System.Logger LOG = System.getLogger(ExportSettings.class.getName());
    private static final String PREFIX = "export.";

    public ExportSettings {
        scriptOptions = Objects.requireNonNullElse(scriptOptions, ScriptOptions.DEFAULTS);
        formats = formats == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(formats));
    }

    static ExportSettings defaults() {
        return new ExportSettings(true, false, ScriptOptions.DEFAULTS, true, Set.of());
    }

    /** The settings of an export: its formats, the options of the script, and whether to open the files. */
    static ExportSettings of(boolean pdf, boolean html, ScriptOptions options, boolean openAfterwards) {
        return of(pdf, html, Set.of(), options, openAfterwards);
    }

    /** {@link #of(boolean, boolean, ScriptOptions, boolean)} with formats of plugins, by their keys. */
    static ExportSettings of(boolean pdf, boolean html, Set<String> formats, ScriptOptions options,
                             boolean openAfterwards) {
        return new ExportSettings(pdf, html, options, openAfterwards, formats);
    }

    /**
     * These settings with the options of a script. Its marked characters are written as in {@code characters}, the
     * characters of the script, if they are among them (case aside).
     */
    public ExportSettings withScriptOptions(ScriptOptions options, List<String> characters) {
        Map<String, Rgb> marks = new LinkedHashMap<>();
        options.marks().forEach((name, colour) -> marks.put(characters.stream()
                .filter(character -> character.equalsIgnoreCase(name)).findFirst().orElse(name), colour));
        return new ExportSettings(pdf, html, options.withMarks(marks, options.scriptPerCharacter()), openAfterwards,
                formats);
    }

    /** These settings with only {@code character} marked, in {@code colour}, in one script. */
    ExportSettings markingOnly(String character, Rgb colour) {
        return new ExportSettings(pdf, html, scriptOptions.withMarks(Map.of(character, colour), false),
                openAfterwards, formats);
    }

    PdfOptions toPdfOptions() {
        return scriptOptions.applyTo(new PdfOptions());
    }

    HtmlOptions toHtmlOptions() {
        return scriptOptions.applyTo(new HtmlOptions(false));
    }

    /** What was chosen to print, for a format of a plugin. */
    Options toOptions() {
        return scriptOptions.applyTo(new Options() { });
    }

    /** The settings of the last export in {@code file}; the defaults for anything missing. */
    public static ExportSettings load(Path file) {
        ExportSettings defaults = defaults();
        Properties properties;
        try {
            properties = SettingsFile.read(file);
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The export settings could not be read from " + file, e);
            return defaults;
        }
        return new ExportSettings(
                flag(properties, "pdf", defaults.pdf()),
                flag(properties, "html", defaults.html()),
                ScriptOptions.DEFAULTS,
                flag(properties, "openAfterwards", defaults.openAfterwards()),
                formats(properties.getProperty(PREFIX + "formats", "")));
    }

    /** Writes the formats and whether to open the files to {@code file}; other entries there stay as they are. */
    public void save(Path file) {
        SettingsFile.update(file, Map.of(
                PREFIX + "pdf", Boolean.toString(pdf),
                PREFIX + "html", Boolean.toString(html),
                PREFIX + "openAfterwards", Boolean.toString(openAfterwards),
                PREFIX + "formats", String.join(",", formats)));
    }

    /** The keys of formats, apart by commas. */
    private static Set<String> formats(String value) {
        Set<String> keys = new TreeSet<>();
        for (String key : value.split(",")) {
            if (!key.isBlank()) {
                keys.add(key.strip());
            }
        }
        return keys;
    }

    private static boolean flag(Properties properties, String key, boolean fallback) {
        String value = properties.getProperty(PREFIX + key);
        return value == null ? fallback : Boolean.parseBoolean(value.strip());
    }
}
