package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.ui.editorui.print.ScriptOptions;
import at.hsol.fountainizer.ui.editorui.print.ScriptProperties;
import org.junit.jupiter.api.Test;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Title page and options in the text of a script (spec, 4.17). */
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
}
