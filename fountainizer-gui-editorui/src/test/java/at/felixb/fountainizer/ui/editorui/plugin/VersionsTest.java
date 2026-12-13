package at.felixb.fountainizer.ui.editorui.plugin;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Versions are compared number by number. */
class VersionsTest {

    @Test
    void numbersAreComparedAsNumbers() {
        assertTrue(Versions.compare("1.10", "1.9") > 0);
        assertTrue(Versions.compare("0.1.0", "0.2") < 0);
        assertTrue(Versions.compare("2", "1.99.99") > 0);
    }

    @Test
    void missingPartsAreZero() {
        assertEquals(0, Versions.compare("1.0", "1.0.0"));
        assertEquals(0, Versions.compare(" 1.2 ", "1.2"));
    }

    @Test
    void wordsAreComparedAsText() {
        assertTrue(Versions.compare("1.0-beta", "1.0-alpha") > 0);
    }
}
