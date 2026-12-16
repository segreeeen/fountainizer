package at.felixb.fountainizer.ui.editorui.common;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A colour and its text. */
class ColourTest {

    @Test
    void aColourAsText() {
        assertEquals(new Colour(0xff, 0xf5, 0x9d), Colour.of("#FFF59D"));
        assertEquals(new Colour(0xff, 0xf5, 0x9d), Colour.of("fff59d"));
        assertEquals("#fff59d", Colour.hex(new Colour(0xff, 0xf5, 0x9d)));
        assertThrows(IllegalArgumentException.class, () -> Colour.of("yellow"));
        assertThrows(IllegalArgumentException.class, () -> new Colour(256, 0, 0));
    }
}
