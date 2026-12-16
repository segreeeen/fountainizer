package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The details of characters when they are merged or renamed in the editor. */
class CharacterEditsTest {

    @Test
    void mergesDetails() {
        CharacterNotes edward = CharacterNotes.empty("EDWARD").withTraits("charming");
        CharacterNotes ed = CharacterNotes.empty("ED").withGender("male").withTraits("old")
                .withBackground("Lives in Ashton.");

        CharacterNotes merged = CharacterEdits.merged(edward, ed);

        assertEquals("EDWARD", merged.name());
        assertEquals("male", merged.gender());
        assertEquals("charming, old", merged.traits());
        assertEquals("Lives in Ashton.", merged.background());
    }

    @Test
    void mergingJoinsTheNamesItIsNotATypoOf() {
        CharacterNotes edward = CharacterNotes.empty("EDWARD").withNotTypoOf(List.of("EDWINA"));
        CharacterNotes edwrad = CharacterNotes.empty("EDWRAD").withNotTypoOf(List.of("EDWARD", "EDGAR"));

        assertEquals(List.of("EDWINA", "EDGAR"), CharacterEdits.merged(edward, edwrad).notTypoOf());
    }

    @Test
    void renamingANameItIsNotATypoOf() {
        CharacterNotes marie = CharacterNotes.empty("MARIE").withNotTypoOf(List.of("MARIA", "MARIO"));

        assertEquals(List.of("MARIEKE", "MARIO"),
                CharacterEdits.withNotTypoOfRenamed(marie, "maria", "MARIEKE").notTypoOf());
        assertEquals(List.of("MARIO"), CharacterEdits.withNotTypoOfRenamed(marie, "MARIA", "MARIE").notTypoOf(),
                "a name that then means the character itself is left out");
    }

    @Test
    void aNameItIsNotATypoOfRegardlessOfCase() {
        assertTrue(CharacterEdits.isNotTypoOf(CharacterNotes.empty("MARIE").withNotTypoOf(List.of("MARIA")), "Maria"));
    }
}
