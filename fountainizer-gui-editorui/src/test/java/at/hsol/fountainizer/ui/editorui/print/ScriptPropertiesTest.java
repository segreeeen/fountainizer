package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;
import at.hsol.fountainizer.ui.editorui.print.ScriptProperties;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Title page and options in the text of a script. */
class ScriptPropertiesTest {

    private static final String URTEIL = """
            Title: **Das Urteil**
            Credit: *von*
            Author: _SeGreeeen_
            Revision: Blau
            Contact:
            \tSe Greeeen
            \tÖsterreich

            INT. SAAL - TAG""";

    private static String apply(ScriptProperties properties, String text) {
        return properties.editOf(text).map(edit -> edit.applyTo(text)).orElse(text);
    }

    private static Map<ScriptProperties.Field, String> values(Object... fieldsAndValues) {
        Map<ScriptProperties.Field, String> values = new EnumMap<>(ScriptProperties.Field.class);
        for (int i = 0; i < fieldsAndValues.length; i += 2) {
            values.put((ScriptProperties.Field) fieldsAndValues[i], (String) fieldsAndValues[i + 1]);
        }
        return values;
    }

    @Test
    void readsTheTitlePage() {
        ScriptProperties properties = ScriptProperties.of(URTEIL);
        assertEquals("**Das Urteil**", properties.value(ScriptProperties.Field.TITLE));
        assertEquals("_SeGreeeen_", properties.value(ScriptProperties.Field.AUTHOR));
        assertEquals("Se Greeeen\nÖsterreich", properties.value(ScriptProperties.Field.CONTACT));
        assertEquals("", properties.value(ScriptProperties.Field.NOTES));
        assertEquals(ScriptOptions.DEFAULTS, properties.options());
    }

    @Test
    void nothingChangedChangesNothing() {
        assertEquals(Optional.empty(), ScriptProperties.of(URTEIL).editOf(URTEIL));
        String both = "Author: A\nAuthors: B\nDate: 1.1.\n\nINT. X";
        assertEquals(Optional.empty(), ScriptProperties.of(both).editOf(both), "both author entries stay");
    }

    @Test
    void changedValuesAreWrittenOthersStayAsWritten() {
        ScriptProperties properties = ScriptProperties.of(URTEIL);
        Map<ScriptProperties.Field, String> values = new EnumMap<>(properties.titlePage());
        values.put(ScriptProperties.Field.AUTHOR, "Felix");
        values.put(ScriptProperties.Field.CREDIT, "");
        values.put(ScriptProperties.Field.NOTES, "erste Fassung\nnicht weitergeben");
        String changed = apply(new ScriptProperties(values, properties.options()), URTEIL);
        assertEquals("""
                Title: **Das Urteil**
                Author: Felix
                Revision: Blau
                Contact:
                \tSe Greeeen
                \tÖsterreich
                Notes:
                    erste Fassung
                    nicht weitergeben

                INT. SAAL - TAG""", changed);
    }

    @Test
    void optionsAreTheLastEntryWithWhatDiffersFromTheDefaults() {
        ScriptOptions options = new ScriptOptions(true, false, Options.SortMode.BY_TAKE_COUNT, true, false, "KÖNIG");
        String changed = apply(ScriptProperties.of(URTEIL).withOptions(options), URTEIL);
        assertTrue(changed.contains("\tÖsterreich\nFountainizer: no character page, characters by takes, "
                + "no page numbers, highlight KÖNIG\n\nINT. SAAL"), changed);
        assertEquals(options, ScriptOptions.of(changed));

        // a new entry comes before the options
        Map<ScriptProperties.Field, String> values = new EnumMap<>(ScriptProperties.of(changed).titlePage());
        values.put(ScriptProperties.Field.COPYRIGHT, "2026");
        String again = apply(new ScriptProperties(values, options), changed);
        assertTrue(again.contains("Copyright: 2026\nFountainizer: no character page"), again);

        // back to the defaults: the line goes
        assertEquals(URTEIL, apply(ScriptProperties.of(changed).withOptions(ScriptOptions.DEFAULTS), changed));
    }

    @Test
    void aNewScriptGetsATitlePageAndAnEmptyLine() {
        ScriptProperties properties = new ScriptProperties(
                values(ScriptProperties.Field.TITLE, "Neu", ScriptProperties.Field.DATE, "7. Dez. 2026"),
                ScriptOptions.DEFAULTS);
        assertEquals("Title: Neu\nDraft date: 7. Dez. 2026\n\n", apply(properties, ""));
        assertEquals(Optional.empty(), new ScriptProperties(Map.of(), ScriptOptions.DEFAULTS).editOf(""),
                "empty fields: an empty script");
    }

    @Test
    void aScriptWithoutTitlePageGetsOneOnTop() {
        String text = "INT. HAUS - TAG\n\nBOB\nHallo.";
        ScriptProperties properties = new ScriptProperties(Map.of(), ScriptOptions.parse("no take numbers"));
        assertEquals("Fountainizer: no take numbers\n\n" + text, apply(properties, text));
    }

    @Test
    void emptiedTitlePageIsRemovedWithItsEmptyLine() {
        String text = "Title: Weg\n\nINT. HAUS - TAG";
        assertEquals("INT. HAUS - TAG", apply(new ScriptProperties(Map.of(), ScriptOptions.DEFAULTS), text));
    }

    @Test
    void aByteOrderMarkStaysFirst() {
        String text = "\uFEFF" + URTEIL;
        assertEquals("**Das Urteil**", ScriptProperties.of(text).value(ScriptProperties.Field.TITLE));
        String changed = apply(ScriptProperties.of(text).withOptions(ScriptOptions.parse("no title page")), text);
        assertTrue(changed.startsWith("\uFEFFTitle: **Das Urteil**\n"), changed);
        assertTrue(changed.contains("Österreich\nFountainizer: no title page\n\nINT."), changed);

        String noTitlePage = "\uFEFFINT. HAUS - TAG";
        assertEquals("\uFEFFTitle: Neu\n\nINT. HAUS - TAG", apply(new ScriptProperties(
                Map.of(ScriptProperties.Field.TITLE, "Neu"), ScriptOptions.DEFAULTS), noTitlePage));
    }

    @Test
    void textWithoutKnownFirstKeyHasNoTitlePage() {
        assertEquals(ScriptOptions.DEFAULTS, ScriptOptions.of("Notiz: Fountainizer: no title page\n\nINT. X"));
        assertTrue(ScriptProperties.of("INT. X").titlePage().isEmpty());
    }

    @Test
    void optionWordsAreReadWithoutCaseAndUnknownOnesIgnored() {
        ScriptOptions options = ScriptOptions.parse("No Title Page,  NO   PAGE numbers, whatever, Highlight Mc Clane");
        assertEquals(new ScriptOptions(false, true, Options.SortMode.BY_NAME, true, false, "Mc Clane"), options);
        assertEquals("no title page, no page numbers, highlight Mc Clane", options.format());
        assertEquals("", ScriptOptions.DEFAULTS.format());
    }

    @Test
    void detailsOnTheCharacterPage() {
        assertEquals(java.util.Set.of(at.hsol.fountainizer.core.api.types.CharacterPageDetail.values()),
                ScriptOptions.DEFAULTS.characterDetails(), "all by default");
        ScriptOptions options = ScriptOptions.parse("characters without Background, characters without gender");

        assertEquals(java.util.Set.of(at.hsol.fountainizer.core.api.types.CharacterPageDetail.TRAITS),
                options.characterDetails());
        assertEquals("characters without gender, characters without background", options.format(),
                "in a fixed order");
        assertEquals(options.characterDetails(),
                options.applyTo(new at.hsol.fountainizer.printer.pdf.PdfOptions()).characterPageDetails());
    }

    private static final List<String> RADIO_KEYS = List.of("Narrator", "Studio");

    @Test
    void readsTheKeysOfParserExtensions() {
        ScriptProperties properties = ScriptProperties.of("""
                Title: Radio
                NARRATOR: Anna

                INT. STUDIO - DAY""", RADIO_KEYS);
        assertEquals(List.of("Narrator", "Studio"), List.copyOf(properties.customFields().keySet()));
        assertEquals("Anna", properties.customValue("Narrator"));
        assertEquals("", properties.customValue("Studio"));
    }

    @Test
    void writesOnlyChangedKeysOfParserExtensionsBeforeTheOptions() {
        String text = """
                Title: Radio
                NARRATOR: Anna
                Fountainizer: highlight=JIM

                INT. STUDIO - DAY""";
        ScriptProperties read = ScriptProperties.of(text, RADIO_KEYS);
        ScriptProperties changed = new ScriptProperties(read.titlePage(),
                Map.of("Narrator", "Anna", "Studio", "Funkhaus"), read.options());
        assertEquals("""
                Title: Radio
                NARRATOR: Anna
                Studio: Funkhaus
                Fountainizer: highlight=JIM

                INT. STUDIO - DAY""", apply(changed, text), "the unchanged entry keeps its key as written");
    }

    @Test
    void aBlankValueRemovesTheKeyOfAParserExtension() {
        String text = "Title: Radio\nNarrator: Anna\n\nINT. STUDIO - DAY";
        ScriptProperties read = ScriptProperties.of(text, RADIO_KEYS);
        ScriptProperties changed = new ScriptProperties(read.titlePage(), Map.of("Narrator", " ", "Studio", ""),
                read.options());
        assertEquals("Title: Radio\n\nINT. STUDIO - DAY", apply(changed, text));
    }

    @Test
    void aTitlePageThatStartsWithAKeyOfAParserExtensionIsFound() {
        String text = "Narrator: Anna\n\nINT. STUDIO - DAY";
        ScriptProperties read = ScriptProperties.of(text, RADIO_KEYS);
        assertEquals("Anna", read.customValue("Narrator"));
        ScriptProperties titled = new ScriptProperties(values(ScriptProperties.Field.TITLE, "Radio"),
                read.customFields(), read.options());
        assertEquals("Narrator: Anna\nTitle: Radio\n\nINT. STUDIO - DAY", apply(titled, text),
                "no second title page in front");
    }

    @Test
    void keysOfExtensionsThatAreNotActiveStayAsWritten() {
        String text = "Title: Radio\nProducer: Max\nNarrator: Anna\n\nINT. STUDIO - DAY";
        ScriptProperties read = ScriptProperties.of(text, RADIO_KEYS);
        ScriptProperties changed = new ScriptProperties(values(ScriptProperties.Field.TITLE, "Radio Play"),
                read.customFields(), read.options());
        assertEquals("Title: Radio Play\nProducer: Max\nNarrator: Anna\n\nINT. STUDIO - DAY", apply(changed, text));
    }

    @Test
    void theOptionsNameThePluginsApartBySpaces() {
        ScriptOptions options = ScriptOptions.parse("no take numbers, plugins at.example.sounds  at.example.music");
        assertEquals(java.util.Set.of("at.example.music", "at.example.sounds"), options.plugins());
        assertEquals("no take numbers, plugins at.example.music at.example.sounds", options.format());
        assertEquals(ScriptOptions.DEFAULTS.withPlugins(java.util.Set.of("at.x")), ScriptOptions.parse("plugins at.x"));
    }

    @Test
    void theDialogLeavesThePluginsAsTheTextHasThem() {
        String text = "Title: Radio\nFountainizer: plugins at.example.sounds\n\nINT. STUDIO - DAY";
        ScriptProperties fromDialog = ScriptProperties.of(text).withOptions(ScriptOptions.parse("no take numbers"));
        assertEquals("Title: Radio\nFountainizer: no take numbers, plugins at.example.sounds\n\nINT. STUDIO - DAY",
                apply(fromDialog, text));
        assertEquals(Optional.empty(), ScriptProperties.of(text).withOptions(ScriptOptions.DEFAULTS).editOf(text),
                "options without plugins do not take them away");
    }

    @Test
    void savingNamesThePluginsInTheOptions() {
        String text = "Title: Radio\n\nINT. STUDIO - DAY";
        String named = ScriptProperties.pluginsEditOf(text, java.util.Set.of("at.example.sounds"))
                .map(edit -> edit.applyTo(text)).orElseThrow();
        assertEquals("Title: Radio\nFountainizer: plugins at.example.sounds\n\nINT. STUDIO - DAY", named);
        assertEquals(Optional.empty(), ScriptProperties.pluginsEditOf(named, java.util.Set.of("at.example.sounds")));
        assertEquals(text, ScriptProperties.pluginsEditOf(named, java.util.Set.of())
                .map(edit -> edit.applyTo(named)).orElseThrow(), "without plugins and other options no entry");
        String withoutTitlePage = "INT. STUDIO - DAY";
        assertEquals("Fountainizer: plugins at.a\n\nINT. STUDIO - DAY", ScriptProperties.pluginsEditOf(
                withoutTitlePage, java.util.Set.of("at.a")).map(edit -> edit.applyTo(withoutTitlePage)).orElseThrow());
    }
}
