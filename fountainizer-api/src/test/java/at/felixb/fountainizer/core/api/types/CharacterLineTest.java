package at.felixb.fountainizer.core.api.types;

import org.junit.jupiter.api.Test;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The names in a line over a dialogue, and their colours. */
class CharacterLineTest {

    @Test
    void eachNameWithWhereItStandsWithItsExtension() {
        assertEquals(List.of(new CharacterLine.Speaker("ALICE", 0, 12), new CharacterLine.Speaker("BOB", 15, 18)),
                CharacterLine.speakers("ALICE (O.S.) + BOB"));
        assertEquals(List.of(new CharacterLine.Speaker("BOB", 2, 5)), CharacterLine.speakers("+ BOB +"));
        assertEquals(List.of(), CharacterLine.speakers(null));
    }

    @Test
    void theColourOfANameWithoutCase() {
        Map<String, Rgb> colours = new LinkedHashMap<>();
        colours.put("Alice", new Rgb(1, 2, 3));
        colours.put("ALICE", new Rgb(4, 5, 6));
        Map<String, Rgb> byName = CharacterLine.byName(colours);
        assertEquals(Optional.of(new Rgb(1, 2, 3)), CharacterLine.colourOf(" ALICE ", byName), "the first counts");
        assertEquals(Optional.empty(), CharacterLine.colourOf("BOB", byName));
    }

    @Test
    void aColourAsText() {
        assertEquals(new Rgb(0xff, 0xf5, 0x9d), Rgb.of("#FFF59D"));
        assertEquals(new Rgb(0xff, 0xf5, 0x9d), Rgb.of("fff59d"));
        assertEquals("#fff59d", new Rgb(0xff, 0xf5, 0x9d).hex());
        assertThrows(IllegalArgumentException.class, () -> Rgb.of("yellow"));
        assertThrows(IllegalArgumentException.class, () -> new Rgb(256, 0, 0));
    }
}
