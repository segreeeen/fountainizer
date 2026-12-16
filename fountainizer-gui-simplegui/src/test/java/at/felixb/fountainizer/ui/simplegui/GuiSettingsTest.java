package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuiSettingsTest {

    @Test
    void everyCheckboxEndsUpInTheOptions() {
        GuiSettings s = new GuiSettings(true, false, false, true, Options.SortMode.BY_TAKE_COUNT, false, true,
                true, "McCLANE");
        Options o = s.toOptions();
        assertFalse(o.printTitlePage());
        assertTrue(o.printCharacterPage());
        assertEquals(Options.SortMode.BY_TAKE_COUNT, o.sortCharacters());
        assertFalse(o.numbered().contains(LineType.CHARACTER));
        assertTrue(o.printPageNumber());
        assertEquals(java.util.Map.of("McCLANE", GuiSettings.LIGHT_RED), o.highlightedCharacters());
        assertEquals(612, o.pageLayout().paperWidth(), "the standard page: US Letter");
    }

    @Test
    void highlightWithoutCharacterIsOff() {
        Options o = new GuiSettings(true, false, true, true, null, true, true, true, "  ").toOptions();
        assertTrue(o.highlightedCharacters().isEmpty());
        assertEquals(Options.SortMode.BY_NAME, o.sortCharacters());
    }

    @Test
    void uncheckedHighlightIgnoresTheCharacter() {
        Options o = new GuiSettings(true, false, true, true, null, true, true, false, "ALICE").toOptions();
        assertTrue(o.highlightedCharacters().isEmpty());
    }

    @Test
    void needsAtLeastOneFormat() {
        assertFalse(new GuiSettings(false, false, true, true, null, true, true, false, "").hasOutput());
        assertTrue(new GuiSettings(false, true, true, true, null, true, true, false, "").hasOutput());
    }
}
