package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.printer.html.HtmlOptions;
import at.felixb.fountainizer.printer.pdf.PdfOptions;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.Collections;
import java.util.Set;
import java.util.TreeSet;

/**
 * What the export dialog offers, the same as simplegui. Formats and "open afterwards" are remembered for
 * the next export, in {@code ~/.fountainizer/settings.properties}; what the print contains comes from the script
 * ({@link ScriptOptions}).
 *
 * @param pdf                write a PDF
 * @param html               write an HTML file
 * @param titlePage          print the title page
 * @param characterPage      print the character index
 * @param sort               order of the character index
 * @param takeNumbers        print take numbers next to character lines
 * @param pageNumbers        print page numbers
 * @param highlightCharacter the character whose lines are printed in red; empty for none
 * @param openAfterwards     open the written files
 * @param characterDetails   what the character page prints of each character besides name and takes
 * @param formats            the keys of the formats of plugins to write ({@link PluginFormat#key()}); also of
 *                           formats whose plugin is not there, so that they are chosen again once it is
 * @param numbered           the kinds of lines numbered besides takes and pages, as in {@link ScriptOptions}
 * @param characterStyle     how the name over a dialogue is set apart
 * @param singleBlankLines   print empty lines one after another as one
 */
public record ExportSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                      boolean takeNumbers, boolean pageNumbers, String highlightCharacter, boolean openAfterwards,
                      Set<CharacterPageDetail> characterDetails, Set<String> formats, Set<LineType> numbered,
                      Set<TextEmphasis> characterStyle, boolean singleBlankLines) {

    private static final System.Logger LOG = System.getLogger(ExportSettings.class.getName());
    private static final String PREFIX = "export.";

    public ExportSettings {
        sort = sort == null ? Options.SortMode.BY_NAME : sort;
        highlightCharacter = highlightCharacter == null ? "" : highlightCharacter.strip();
        characterDetails = characterDetails == null ? Set.of() : Set.copyOf(characterDetails);
        formats = formats == null ? Set.of() : Collections.unmodifiableSet(new TreeSet<>(formats));
        numbered = numbered == null ? Set.of() : Set.copyOf(numbered);
        characterStyle = characterStyle == null ? Set.of() : Set.copyOf(characterStyle);
    }

    /** Without numbered lines besides takes and pages, plain names and the empty lines as written. */
    public ExportSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                          boolean takeNumbers, boolean pageNumbers, String highlightCharacter, boolean openAfterwards,
                          Set<CharacterPageDetail> characterDetails, Set<String> formats) {
        this(pdf, html, titlePage, characterPage, sort, takeNumbers, pageNumbers, highlightCharacter, openAfterwards,
                characterDetails, formats, Set.of(), Set.of(), false);
    }

    /** Without formats of plugins. */
    public ExportSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                          boolean takeNumbers, boolean pageNumbers, String highlightCharacter, boolean openAfterwards,
                          Set<CharacterPageDetail> characterDetails) {
        this(pdf, html, titlePage, characterPage, sort, takeNumbers, pageNumbers, highlightCharacter, openAfterwards,
                characterDetails, Set.of());
    }

    /** With the details on the character page by default: those are the script's, not kept with the last export. */
    public ExportSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                   boolean takeNumbers, boolean pageNumbers, String highlightCharacter, boolean openAfterwards) {
        this(pdf, html, titlePage, characterPage, sort, takeNumbers, pageNumbers, highlightCharacter, openAfterwards,
                ScriptOptions.DEFAULTS.characterDetails());
    }

    static ExportSettings defaults() {
        return new ExportSettings(true, false, true, true, Options.SortMode.BY_NAME, true, true, "", true);
    }

    /** The settings of an export: its formats, the options of the script, and whether to open the files. */
    static ExportSettings of(boolean pdf, boolean html, ScriptOptions options, boolean openAfterwards) {
        return of(pdf, html, Set.of(), options, openAfterwards);
    }

    /** {@link #of(boolean, boolean, ScriptOptions, boolean)} with formats of plugins, by their keys. */
    static ExportSettings of(boolean pdf, boolean html, Set<String> formats, ScriptOptions options,
                             boolean openAfterwards) {
        return new ExportSettings(pdf, html, options.titlePage(), options.characterPage(), options.sort(),
                options.takeNumbers(), options.pageNumbers(), options.highlight(), openAfterwards,
                options.characterDetails(), formats, options.numbered(), options.characterStyle(),
                options.singleBlankLines());
    }

    /** The same settings, highlighting {@code character} ("" for none). */
    ExportSettings withHighlightCharacter(String character) {
        return new ExportSettings(pdf, html, titlePage, characterPage, sort, takeNumbers, pageNumbers, character,
                openAfterwards, characterDetails, formats, numbered, characterStyle, singleBlankLines);
    }

    /** The options of the script in these settings: they are the script's, not the last export's. */
    public ScriptOptions scriptOptions() {
        return new ScriptOptions(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlightCharacter,
                characterDetails).withPrint(numbered, characterStyle, singleBlankLines);
    }

    /**
     * These settings with the options of a script. Its highlighted character is written as in {@code characters},
     * the characters of the script, if it is one of them (case aside).
     */
    public ExportSettings withScriptOptions(ScriptOptions options, List<String> characters) {
        String highlight = characters.stream().filter(name -> name.equalsIgnoreCase(options.highlight()))
                .findFirst().orElse(options.highlight());
        return new ExportSettings(pdf, html, options.titlePage(), options.characterPage(), options.sort(),
                options.takeNumbers(), options.pageNumbers(), highlight, openAfterwards, options.characterDetails(),
                formats, options.numbered(), options.characterStyle(), options.singleBlankLines());
    }

    PdfOptions toPdfOptions() {
        return applyTo(new PdfOptions());
    }

    HtmlOptions toHtmlOptions() {
        return applyTo(new HtmlOptions(false));
    }

    /** What was chosen to print, for a format of a plugin. */
    Options toOptions() {
        return applyTo(new Options() { });
    }

    private <T extends Options> T applyTo(T options) {
        return scriptOptions().applyTo(options);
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
                flag(properties, "titlePage", defaults.titlePage()),
                flag(properties, "characterPage", defaults.characterPage()),
                sort(properties.getProperty(PREFIX + "sort"), defaults.sort()),
                flag(properties, "takeNumbers", defaults.takeNumbers()),
                flag(properties, "pageNumbers", defaults.pageNumbers()),
                properties.getProperty(PREFIX + "highlightCharacter", ""),
                flag(properties, "openAfterwards", defaults.openAfterwards()),
                ScriptOptions.DEFAULTS.characterDetails(),
                formats(properties.getProperty(PREFIX + "formats", "")));
    }

    /** Writes the settings to {@code file}; other entries there stay as they are. */
    public void save(Path file) {
        SettingsFile.update(file, Map.of(
                PREFIX + "pdf", Boolean.toString(pdf),
                PREFIX + "html", Boolean.toString(html),
                PREFIX + "titlePage", Boolean.toString(titlePage),
                PREFIX + "characterPage", Boolean.toString(characterPage),
                PREFIX + "sort", sort.name().toLowerCase(Locale.ROOT),
                PREFIX + "takeNumbers", Boolean.toString(takeNumbers),
                PREFIX + "pageNumbers", Boolean.toString(pageNumbers),
                PREFIX + "highlightCharacter", highlightCharacter,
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

    private static Options.SortMode sort(String value, Options.SortMode fallback) {
        if (value == null) {
            return fallback;
        }
        try {
            return Options.SortMode.valueOf(value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
