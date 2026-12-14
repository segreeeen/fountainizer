package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.print.ScriptProperties;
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
    void optionsAreNotWrittenOnTheTitlePageAndTheEntryOfOlderVersionsGoes() {
        ScriptOptions options = new ScriptOptions(true, false, Options.SortMode.BY_TAKE_COUNT, true, false, "KÖNIG");
        assertEquals(Optional.empty(), ScriptProperties.of(URTEIL).withOptions(options).editOf(URTEIL));

        String old = URTEIL.replace("\n\nINT. SAAL", "\nFountainizer: no title page\n\nINT. SAAL");
        assertEquals(ScriptOptions.parse("no title page"), ScriptProperties.of(old).options(), "read from there");
        assertEquals(URTEIL, apply(ScriptProperties.of(old), old));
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
        ScriptProperties properties = new ScriptProperties(values(ScriptProperties.Field.TITLE, "Haus"),
                ScriptOptions.parse("no take numbers"));
        assertEquals("Title: Haus\n\n" + text, apply(properties, text));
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
        Map<ScriptProperties.Field, String> values = new EnumMap<>(ScriptProperties.of(text).titlePage());
        values.put(ScriptProperties.Field.COPYRIGHT, "2026");
        String changed = apply(new ScriptProperties(values, ScriptOptions.DEFAULTS), text);
        assertTrue(changed.startsWith("\uFEFFTitle: **Das Urteil**\n"), changed);
        assertTrue(changed.contains("Österreich\nCopyright: 2026\n\nINT."), changed);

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
        assertEquals("no title page, no page numbers, mark Mc Clane #fff59d", options.format());
        assertEquals("", ScriptOptions.DEFAULTS.format());
    }

    @Test
    void detailsOnTheCharacterPage() {
        assertEquals(java.util.Set.of(at.felixb.fountainizer.core.api.types.CharacterPageDetail.values()),
                ScriptOptions.DEFAULTS.characterDetails(), "all by default");
        ScriptOptions options = ScriptOptions.parse("characters without Background, characters without gender");

        assertEquals(java.util.Set.of(at.felixb.fountainizer.core.api.types.CharacterPageDetail.TRAITS),
                options.characterDetails());
        assertEquals("characters without gender, characters without background", options.format(),
                "in a fixed order");
        assertEquals(options.characterDetails(),
                options.applyTo(new at.felixb.fountainizer.printer.pdf.PdfOptions()).characterPageDetails());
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
    void writesOnlyChangedKeysOfParserExtensions() {
        String text = """
                Title: Radio
                NARRATOR: Anna

                INT. STUDIO - DAY""";
        ScriptProperties read = ScriptProperties.of(text, RADIO_KEYS);
        ScriptProperties changed = new ScriptProperties(read.titlePage(),
                Map.of("Narrator", "Anna", "Studio", "Funkhaus"), read.options());
        assertEquals("""
                Title: Radio
                NARRATOR: Anna
                Studio: Funkhaus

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
    void theOptionsAreReadFromTheBlockAtTheEndElseFromTheTitlePage() {
        String block = "\n\n/* Fountainizer\nOptions: no take numbers, highlight JIM\nPlugins: at.b at.a\n*/\n";
        String text = "Title: Radio\nFountainizer: no title page\n\nINT. STUDIO - DAY" + block;
        ScriptOptions options = ScriptOptions.of(text);
        assertEquals(ScriptOptions.parse("no take numbers, highlight JIM, plugins at.a at.b"), options,
                "the block, not the title page");
        assertEquals(Map.of("Options", "no take numbers, mark JIM #fff59d", "Plugins", "at.a at.b"), options.entries());
        assertEquals(options, ScriptOptions.of(options.entries()));
        assertEquals(ScriptOptions.parse("no title page"), ScriptOptions.of(text.replace(block, "")),
                "without them in the block: the title page, as older versions wrote it");
        assertEquals(Map.of("Options", "", "Plugins", ""), ScriptOptions.DEFAULTS.entries());
    }

    @Test
    void thePluginsAreFoundEvenIfTheTitlePageStartsWithAKeyOfAMissingPlugin() {
        String text = "Sprecher: Anna\n\nINT. STUDIO - DAY\n\n/* Fountainizer\nPlugins: at.example.sounds\n*/\n";
        assertEquals(java.util.Set.of("at.example.sounds"), ScriptOptions.of(text).plugins());
    }
}
