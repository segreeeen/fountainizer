package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.ui.editorui.text.PlaceholderName;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Name of a script that was never saved: title or start of the text, as a file name of at most 15 characters. */
class PlaceholderNameTest {

    @Test
    void titleWithUnderscores() {
        assertEquals("Das_Urteil", PlaceholderName.of("Das Urteil", "Title: Das Urteil\n"));
    }

    @Test
    void longNameShortenedInTheMiddle() {
        assertEquals("Die_un...hichte", PlaceholderName.of("Die unglaubliche Geschichte", ""));
    }

    @Test
    void exactlyFifteenCharactersStay() {
        assertEquals("Fifteen_charact", PlaceholderName.of("Fifteen charact", ""));
    }

    @Test
    void withoutTitleTheFirstLineOfText() {
        assertEquals("INT._H..._-_DAY", PlaceholderName.of(null, "\n\nINT. HOUSE - DAY\n\nJim sits."));
        assertEquals("Kurz", PlaceholderName.of("  ", "Kurz\nmehr"));
    }

    @Test
    void charactersNotAllowedInFileNamesAreLeftOut() {
        assertEquals("Wer_Ich!", PlaceholderName.of("Wer? Ich!", ""));
        assertEquals("ab", PlaceholderName.of("a/b", ""));
    }

    @Test
    void emptyTextGivesNoName() {
        assertEquals("", PlaceholderName.of(null, "\n  \n"));
    }
}
