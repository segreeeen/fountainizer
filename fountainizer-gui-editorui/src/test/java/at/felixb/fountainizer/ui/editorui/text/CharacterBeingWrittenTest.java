package at.felixb.fountainizer.ui.editorui.text;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CharacterBeingWrittenTest {

    @Test
    void aLineInCapitalsAfterAnEmptyLineIsACharacter() {
        assertTrue(LineEdits.looksLikeCharacter("", "FELIX"));
        assertTrue(LineEdits.looksLikeCharacter(null, "FELIX (V.O.)"));
        assertTrue(LineEdits.looksLikeCharacter("", "@McCLANE"));
    }

    @Test
    void notRightBelowAnotherLine() {
        assertFalse(LineEdits.looksLikeCharacter("Er geht.", "FELIX"));
    }

    @Test
    void headingsTransitionsAndOtherTextAreNoCharacter() {
        assertFalse(LineEdits.looksLikeCharacter("", "INT. KÜCHE - TAG"));
        assertFalse(LineEdits.looksLikeCharacter("", "CUT TO:"));
        assertFalse(LineEdits.looksLikeCharacter("", "Felix geht."));
        assertFalse(LineEdits.looksLikeCharacter("", ""));
    }
}
