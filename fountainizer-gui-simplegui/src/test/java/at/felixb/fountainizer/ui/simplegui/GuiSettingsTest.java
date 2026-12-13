package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.printer.pdf.PdfOptions;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class GuiSettingsTest {

    @Test
    void everyCheckboxEndsUpInTheOptions() {
        GuiSettings s = new GuiSettings(true, false, false, true, Options.SortMode.BY_TAKE_COUNT, false, true,
                true, "McCLANE");
        PdfOptions o = s.toPdfOptions();
        assertFalse(o.printTitlePage());
        assertTrue(o.printCharacterPage());
        assertEquals(Options.SortMode.BY_TAKE_COUNT, o.sortCharacters());
        assertFalse(o.printTakeNumber());
        assertTrue(o.printPageNumber());
        assertTrue(o.customCharacterScript());
        assertEquals("McCLANE", o.getCustomCharacter());
    }

    @Test
    void highlightWithoutCharacterIsOff() {
        PdfOptions o = new GuiSettings(true, false, true, true, null, true, true, true, "  ").toPdfOptions();
        assertFalse(o.customCharacterScript());
        assertNull(o.getCustomCharacter());
        assertEquals(Options.SortMode.BY_NAME, o.sortCharacters());
    }

    @Test
    void uncheckedHighlightIgnoresTheCharacter() {
        PdfOptions o = new GuiSettings(true, false, true, true, null, true, true, false, "ALICE").toPdfOptions();
        assertFalse(o.customCharacterScript());
    }

    @Test
    void needsAtLeastOneFormat() {
        assertFalse(new GuiSettings(false, false, true, true, null, true, true, false, "").hasOutput());
        assertTrue(new GuiSettings(false, true, true, true, null, true, true, false, "").hasOutput());
    }
}
