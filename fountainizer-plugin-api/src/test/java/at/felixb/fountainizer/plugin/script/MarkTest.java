package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.plugin.component.Color;
import org.junit.jupiter.api.Test;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class MarkTest {

    @Test
    void aMarkGoesForward() {
        assertThrows(IllegalArgumentException.class, () -> Mark.of(-1, 2, MarkStyle.wavy(Color.ACCENT)));
        assertThrows(IllegalArgumentException.class, () -> Mark.of(5, 4, MarkStyle.wavy(Color.ACCENT)));
        assertEquals(Optional.of("Hinweis"), Mark.of(4, 4, MarkStyle.wavy(Color.ACCENT), "Hinweis").tooltip());
    }

    @Test
    void stylesAreEqualByKindAndColor() {
        assertEquals(MarkStyle.wavy(Color.hex("#3a7bd5")), MarkStyle.wavy(Color.rgb(0x3a, 0x7b, 0xd5)));
        assertNotEquals(MarkStyle.wavy(Color.ACCENT), MarkStyle.underline(Color.ACCENT));
        assertEquals(MarkStyle.Kind.BACKGROUND, MarkStyle.background(Color.ACCENT).kind());
    }
}
