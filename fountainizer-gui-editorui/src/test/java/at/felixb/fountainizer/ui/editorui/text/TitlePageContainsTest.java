package at.felixb.fountainizer.ui.editorui.text;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TitlePageContainsTest {

    @Test
    void linesUpToTheFirstEmptyLineAfterAKnownKey() {
        List<String> lines = List.of("Title: X", "Author: Y", "", "INT. HOUSE");
        assertTrue(TitlePage.contains(lines, 0, List.of()));
        assertTrue(TitlePage.contains(lines, 1, List.of()));
        assertTrue(TitlePage.contains(lines, 2, List.of()), "the empty line itself may still get a key");
        assertFalse(TitlePage.contains(lines, 3, List.of()));
    }

    @Test
    void anUnknownFirstKeyStartsNoTitlePage() {
        List<String> lines = List.of("Titel: X", "Autor: Y");
        assertFalse(TitlePage.contains(lines, 1, List.of()));
    }

    @Test
    void aKeyOfAnExtensionStartsATitlePage() {
        List<String> lines = List.of("\uFEFFSprecher:  Anna", "Title: X");
        assertTrue(TitlePage.contains(lines, 1, List.of("Sprecher")));
    }

    @Test
    void beyondTheLastLine() {
        assertFalse(TitlePage.contains(List.of("Title: X"), 1, List.of()));
    }
}
