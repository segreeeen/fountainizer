package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.printer.html.HtmlOptions;
import at.hsol.fountainizer.printer.pdf.PdfOptions;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;

/**
 * What the export dialog offers (spec, 4.4), the same as simplegui. Remembered for the next export, in
 * {@code ~/.fountainizer/settings.properties}.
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
 */
record ExportSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                      boolean takeNumbers, boolean pageNumbers, String highlightCharacter, boolean openAfterwards) {

    private static final System.Logger LOG = System.getLogger(ExportSettings.class.getName());
    private static final String PREFIX = "export.";

    ExportSettings {
        sort = sort == null ? Options.SortMode.BY_NAME : sort;
        highlightCharacter = highlightCharacter == null ? "" : highlightCharacter.strip();
    }

    static ExportSettings defaults() {
        return new ExportSettings(true, false, true, true, Options.SortMode.BY_NAME, true, true, "", true);
    }

    /** At least one format is chosen. */
    boolean hasOutput() {
        return pdf || html;
    }

    /** The same settings, highlighting {@code character} ("" for none). */
    ExportSettings withHighlightCharacter(String character) {
        return new ExportSettings(pdf, html, titlePage, characterPage, sort, takeNumbers, pageNumbers, character,
                openAfterwards);
    }

    PdfOptions toPdfOptions() {
        return applyTo(new PdfOptions());
    }

    HtmlOptions toHtmlOptions() {
        return applyTo(new HtmlOptions(false));
    }

    private <T extends Options> T applyTo(T options) {
        options.setPrintTitlePage(titlePage);
        options.setPrintCharacterPage(characterPage);
        options.setSortCharacters(sort);
        options.setPrintTakeNumbers(takeNumbers);
        options.setPrintPageNumbers(pageNumbers);
        boolean highlight = !highlightCharacter.isEmpty();
        options.setCustomCharacterScript(highlight);
        options.setCustomCharacter(highlight ? highlightCharacter : null);
        options.setPageLayout(Theme.pageLayout()); // not an export setting: the same for every export (spec, 4.14)
        return options;
    }

    /** The settings of the last export in {@code file}; the defaults for anything missing. */
    static ExportSettings load(Path file) {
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
                flag(properties, "openAfterwards", defaults.openAfterwards()));
    }

    /** Writes the settings to {@code file}; other entries there stay as they are. */
    void save(Path file) {
        SettingsFile.update(file, Map.of(
                PREFIX + "pdf", Boolean.toString(pdf),
                PREFIX + "html", Boolean.toString(html),
                PREFIX + "titlePage", Boolean.toString(titlePage),
                PREFIX + "characterPage", Boolean.toString(characterPage),
                PREFIX + "sort", sort.name().toLowerCase(Locale.ROOT),
                PREFIX + "takeNumbers", Boolean.toString(takeNumbers),
                PREFIX + "pageNumbers", Boolean.toString(pageNumbers),
                PREFIX + "highlightCharacter", highlightCharacter,
                PREFIX + "openAfterwards", Boolean.toString(openAfterwards)));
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
