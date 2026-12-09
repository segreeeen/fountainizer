package at.hsol.fountainizer.core.api.types;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The block with the details of the characters at the end of a script (spec, 6.11). */
class CharacterDetailsBlockTest {

    private static final String BLOCK = """
            /* Fountainizer: Characters

            EDWARD
            Gender: male
            Traits: storyteller, charming
            Background:
               Grew up in Ashton.

               Tells stories.

            SANDRA
            Gender: female
            Age: 30
            */
            """;

    @Test
    void readsTheBlockAtTheEnd() {
        CharacterDetailsBlock.Split split = CharacterDetailsBlock.split("INT. HOUSE - DAY\n\n" + BLOCK + "\n");

        assertEquals("INT. HOUSE - DAY", split.script());
        assertEquals(List.of("EDWARD", "SANDRA"), List.copyOf(split.details().keySet()));
        CharacterDetails edward = split.details().get("EDWARD");
        assertEquals("male", edward.gender());
        assertEquals("storyteller, charming", edward.traits());
        assertEquals("Grew up in Ashton.\n\nTells stories.", edward.background());
        assertEquals(List.of("Age: 30"), split.details().get("SANDRA").other(), "unknown lines are kept");
    }

    @Test
    void writesWhatItReads() {
        Map<String, CharacterDetails> details = CharacterDetailsBlock.split(BLOCK).details();

        assertEquals(BLOCK, CharacterDetailsBlock.write(details.values()));
    }

    @Test
    void onlyAtTheVeryEnd() {
        String text = BLOCK + "\nINT. HOUSE - DAY\n";

        CharacterDetailsBlock.Split split = CharacterDetailsBlock.split(text);

        assertEquals(text, split.script());
        assertTrue(split.details().isEmpty());
    }

    @Test
    void joinsScriptAndBlock() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withGender("male");

        assertEquals("FADE IN:\n\n/* Fountainizer: Characters\n\nEDWARD\nGender: male\n*/\n",
                CharacterDetailsBlock.join("FADE IN:", List.of(edward)));
        assertEquals("FADE IN:", CharacterDetailsBlock.join("FADE IN:", List.of(CharacterDetails.empty("ED"))),
                "no block without details");
    }

    @Test
    void anEndOfCommentInAValueDoesNotEndTheBlock() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withTraits("a */ b");

        String block = CharacterDetailsBlock.write(List.of(edward));

        assertEquals("a * / b", CharacterDetailsBlock.split(block).details().get("EDWARD").traits());
    }

    @Test
    void mergesDetails() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withTraits("charming");
        CharacterDetails ed = CharacterDetails.empty("ED").withGender("male").withTraits("old")
                .withBackground("Lives in Ashton.");

        CharacterDetails merged = edward.mergedWith(ed);

        assertEquals("EDWARD", merged.name());
        assertEquals("male", merged.gender());
        assertEquals("charming, old", merged.traits());
        assertEquals("Lives in Ashton.", merged.background());
    }

    @Test
    void readsAndWritesTheNamesItIsNotATypoOf() {
        String block = """
                /* Fountainizer: Characters

                MARIE
                Gender: female
                Not a typo of: MARIA, MARIO
                */
                """;

        CharacterDetails marie = CharacterDetailsBlock.split(block).details().get("MARIE");

        assertEquals(List.of("MARIA", "MARIO"), marie.notTypoOf());
        assertEquals(List.of(), marie.other(), "not an unknown line");
        assertEquals(block, CharacterDetailsBlock.write(List.of(marie)));
    }

    @Test
    void aCharacterWithOnlyNamesItIsNotATypoOfIsWritten() {
        CharacterDetails marie = CharacterDetails.empty("MARIE").withNotTypoOf(List.of("MARIA"));

        assertEquals("/* Fountainizer: Characters\n\nMARIE\nNot a typo of: MARIA\n*/\n",
                CharacterDetailsBlock.write(List.of(marie)));
    }

    @Test
    void namesItIsNotATypoOfLeaveOutEmptyOnesDuplicatesAndItself() {
        CharacterDetails marie = CharacterDetails.empty("MARIE")
                .withNotTypoOf(List.of(" MARIA ", "", "maria", "Marie", "MARIO"));

        assertEquals(List.of("MARIA", "MARIO"), marie.notTypoOf());
        assertTrue(marie.isNotTypoOf("Maria"));
    }

    @Test
    void mergingJoinsTheNamesItIsNotATypoOf() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withNotTypoOf(List.of("EDWINA"));
        CharacterDetails edwrad = CharacterDetails.empty("EDWRAD").withNotTypoOf(List.of("EDWARD", "EDGAR"));

        assertEquals(List.of("EDWINA", "EDGAR"), edward.mergedWith(edwrad).notTypoOf());
    }

    @Test
    void renamingANameItIsNotATypoOf() {
        CharacterDetails marie = CharacterDetails.empty("MARIE").withNotTypoOf(List.of("MARIA", "MARIO"));

        assertEquals(List.of("MARIEKE", "MARIO"), marie.withNotTypoOfRenamed("maria", "MARIEKE").notTypoOf());
        assertEquals(List.of("MARIO"), marie.withNotTypoOfRenamed("MARIA", "MARIE").notTypoOf(),
                "a name that then means the character itself is left out");
    }
}
