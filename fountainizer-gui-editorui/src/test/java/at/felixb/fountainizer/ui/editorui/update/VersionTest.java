package at.felixb.fountainizer.ui.editorui.update;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class VersionTest {

    private static Version v(String text) {
        return Version.of(text).orElseThrow();
    }

    @Test
    void numbersAreComparedAsNumbers() {
        assertTrue(v("1.10.0").isNewerThan(v("1.9.0")));
        assertTrue(v("1.0.1").isNewerThan(v("1.0.0")));
        assertTrue(v("2.0.0").isNewerThan(v("1.99.99")));
        assertFalse(v("1.0.0").isNewerThan(v("1.0.1")));
    }

    @Test
    void missingPartsAreZero() {
        assertEquals(0, v("1.0").compareTo(v("1.0.0")));
        assertTrue(v("1.0.0.1").isNewerThan(v("1.0")));
    }

    @Test
    void aSnapshotComesBeforeItsRelease() {
        assertTrue(v("1.0.1").isNewerThan(v("1.0.1-SNAPSHOT")));
        assertTrue(v("1.0.1-SNAPSHOT").isNewerThan(v("1.0.0")));
        assertTrue(v("1.0.1-SNAPSHOT").snapshot());
    }

    @Test
    void otherTextIsNoVersion() {
        assertTrue(Version.of("1.0.0-beta").isEmpty());
        assertTrue(Version.of("").isEmpty());
        assertTrue(Version.of(null).isEmpty());
        assertTrue(Version.of("99999999999.0").isEmpty());
    }
}
