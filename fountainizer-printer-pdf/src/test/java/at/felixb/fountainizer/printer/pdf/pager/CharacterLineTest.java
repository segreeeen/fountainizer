package at.felixb.fountainizer.printer.pdf.pager;

import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.printer.pdf.TestRgb;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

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
        colours.put("Alice", new TestRgb(1, 2, 3));
        colours.put("ALICE", new TestRgb(4, 5, 6));
        Map<String, Rgb> byName = CharacterLine.byName(colours);
        assertEquals(Optional.of(new TestRgb(1, 2, 3)), CharacterLine.colourOf(" ALICE ", byName), "the first counts");
        assertEquals(Optional.empty(), CharacterLine.colourOf("BOB", byName));
    }

}
