package at.felixb.fountainizer.printer.pdf.pager;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The chosen character is highlighted on all of its lines: with extension, in a group, in any case. */
class CustomCharacterTest {

    @Test
    void matchesNameWithAndWithoutExtension() {
        assertTrue(StandardPager.speaksCustomCharacter("ROBERT", "Robert"));
        assertTrue(StandardPager.speaksCustomCharacter("ROBERT (V.O.)", "robert"));
        assertTrue(StandardPager.speaksCustomCharacter("McCLANE", "MCCLANE"));
    }

    @Test
    void matchesEverySpeakerOfAGroup() {
        assertTrue(StandardPager.speaksCustomCharacter("ALICE + BOB", "bob"));
        assertTrue(StandardPager.speaksCustomCharacter("ALICE (O.S.) + BOB", "alice"));
    }

    @Test
    void doesNotMatchOtherNames() {
        assertFalse(StandardPager.speaksCustomCharacter("ROBERTA", "robert"));
        assertFalse(StandardPager.speaksCustomCharacter("ROBERT", null));
        assertFalse(StandardPager.speaksCustomCharacter("ROBERT", " "));
    }
}
