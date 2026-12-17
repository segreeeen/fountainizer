package at.felixb.fountainizer.ui.editorui.text;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Which keys of the title page are suggested where. */
class TitleKeysTest {

    private static final List<String> TITLE_PAGE = List.of(
            "Title: Das Urteil",
            "Author: SeGreeeen",
            "",
            "INT. SAAL - TAG");

    private static Optional<TitleKeys.Typed> at(List<String> lines, int line, String before) {
        return TitleKeys.at(lines, line, before, "", false);
    }

    private static List<String> suggest(List<String> lines, int line, String prefix, String... extensionKeys) {
        return TitleKeys.suggest(lines, line, new TitleKeys.Typed(prefix), List.of(extensionKeys));
    }

    @Test
    void inANewLineOfTheTitlePage() {
        List<String> lines = List.of("Title: Das Urteil", "", "", "INT. SAAL - TAG");
        assertEquals(Optional.of(new TitleKeys.Typed("")), at(lines, 1, ""), "the new line after Enter");
        assertEquals(Optional.of(new TitleKeys.Typed("Dr")), at(lines, 1, "Dr"));
        assertEquals(Optional.of(new TitleKeys.Typed("Draft d")), at(lines, 1, "Draft d"));
    }

    @Test
    void notWhereNoKeyCanBe() {
        assertTrue(at(TITLE_PAGE, 3, "INT").isEmpty(), "below the title page");
        assertTrue(at(List.of("INT. SAAL - TAG", "Ti"), 1, "Ti").isEmpty(), "the text has no title page");
        assertTrue(at(TITLE_PAGE, 1, "Author:").isEmpty(), "the key is written");
        assertTrue(at(TITLE_PAGE, 1, "    Se").isEmpty(), "an indented line continues a value");
        assertTrue(TitleKeys.at(TITLE_PAGE, 1, "Au", "thor", false).isEmpty(), "only at the end of the line");
        assertEquals(Optional.of(new TitleKeys.Typed("Ti")), at(List.of("Ti"), 0, "Ti"),
                "the first line once something is typed");
        assertTrue(at(List.of(""), 0, "").isEmpty(), "an empty first line only when asked");
        assertEquals(Optional.of(new TitleKeys.Typed("Ti")), TitleKeys.at(List.of("Ti"), 0, "Ti", "", true));
    }

    @Test
    void onlyKeysTheTitlePageDoesNotHaveYet() {
        List<String> lines = List.of("Title: Das Urteil", "", "Author: SeGreeeen", "Date: 2.1.2016", "",
                "INT. SAAL - TAG");
        assertEquals(List.of("Credit", "Source", "Contact", "Notes", "Copyright", "Revision"),
                suggest(lines, 1, ""), "also the keys below the cursor line; Date counts as Draft date");
    }

    @Test
    void whatIsTypedFiltersInAnyCase() {
        List<String> lines = List.of("Title: X", "co");
        assertEquals(List.of("Contact", "Copyright"), suggest(lines, 1, "co"));
        assertEquals(List.of("Draft date"), suggest(lines, 1, "DRAFT"));
        assertEquals(List.of(), suggest(lines, 1, "Ti"), "the title is there already");
    }

    @Test
    void keysOfExtensionsAfterTheBuiltInOnes() {
        List<String> lines = List.of("Title: X", "", "Sounds: on");
        assertEquals(List.of("Revision", "Rating"), suggest(lines, 1, "R", "Rating", "Revision"),
                "a built-in key of an extension only once");
        assertEquals(List.of("Studio"), suggest(lines, 1, "St", "Sounds", "Studio"), "Sounds is there already");
    }

    @Test
    void theKeyWithAColonAndASpace() {
        assertEquals("Draft date: ", TitleKeys.complete("Draft date"));
    }
}
