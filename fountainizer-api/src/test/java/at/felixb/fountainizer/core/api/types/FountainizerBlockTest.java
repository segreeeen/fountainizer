package at.felixb.fountainizer.core.api.types;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The block at the end of a script with what only Fountainizer needs. */
class FountainizerBlockTest {

    private static final String BLOCK = """
            /* Fountainizer
            Options: no character page, highlight EDWARD
            Plugins: at.example.sounds

            Characters:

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
        FountainizerBlock.Split split = FountainizerBlock.split("INT. HOUSE - DAY\n\n" + BLOCK + "\n");

        assertEquals("INT. HOUSE - DAY", split.script());
        assertEquals(Map.of("Options", "no character page, highlight EDWARD", "Plugins", "at.example.sounds"),
                split.entries());
        assertEquals(List.of("EDWARD", "SANDRA"), List.copyOf(split.details().keySet()));
        CharacterDetails edward = split.details().get("EDWARD");
        assertEquals("male", edward.gender());
        assertEquals("storyteller, charming", edward.traits());
        assertEquals("Grew up in Ashton.\n\nTells stories.", edward.background());
        assertEquals(List.of("Age: 30"), split.details().get("SANDRA").other(), "unknown lines are kept");
    }

    @Test
    void writesWhatItReads() {
        FountainizerBlock.Split split = FountainizerBlock.split(BLOCK);

        assertEquals(BLOCK, FountainizerBlock.write(split.entries(), split.details().values()));
    }

    @Test
    void onlyAtTheVeryEnd() {
        String text = BLOCK + "\nINT. HOUSE - DAY\n";

        FountainizerBlock.Split split = FountainizerBlock.split(text);

        assertEquals(text, split.script());
        assertTrue(split.details().isEmpty());
    }

    @Test
    void joinsScriptAndBlock() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withGender("male");

        assertEquals("FADE IN:\n\n/* Fountainizer\nCharacters:\n\nEDWARD\nGender: male\n*/\n",
                FountainizerBlock.join("FADE IN:", Map.of(), List.of(edward)));
        assertEquals("FADE IN:\n\n/* Fountainizer\nPlugins: at.example.sounds\n*/\n",
                FountainizerBlock.join("FADE IN:", Map.of("Plugins", "at.example.sounds", "Options", ""), List.of()),
                "only entries, an empty one left out");
        assertEquals("FADE IN:", FountainizerBlock.join("FADE IN:", Map.of("Options", ""),
                List.of(CharacterDetails.empty("ED"))), "no block without entries and details");
    }

    @Test
    void anEndOfCommentInAValueDoesNotEndTheBlock() {
        CharacterDetails edward = CharacterDetails.empty("EDWARD").withTraits("a */ b");

        String block = FountainizerBlock.write(Map.of("Options", "x */ y"), List.of(edward));

        assertEquals("a * / b", FountainizerBlock.split(block).details().get("EDWARD").traits());
        assertEquals("x * / y", FountainizerBlock.split(block).entries().get("Options"));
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

        CharacterDetails marie = FountainizerBlock.split(block).details().get("MARIE");

        assertEquals(List.of("MARIA", "MARIO"), marie.notTypoOf());
        assertEquals(List.of(), marie.other(), "not an unknown line");
        assertEquals(block.replace("Fountainizer: Characters\n", "Fountainizer\nCharacters:\n"),
                FountainizerBlock.write(Map.of(), List.of(marie)), "written in the new form");
    }

    @Test
    void aCharacterWithOnlyNamesItIsNotATypoOfIsWritten() {
        CharacterDetails marie = CharacterDetails.empty("MARIE").withNotTypoOf(List.of("MARIA"));

        assertEquals("/* Fountainizer\nCharacters:\n\nMARIE\nNot a typo of: MARIA\n*/\n",
                FountainizerBlock.write(Map.of(), List.of(marie)));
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

    @Test
    void readsTheBlockOfOlderVersionsWithOnlyCharacters() {
        FountainizerBlock.Split split = FountainizerBlock.split("""
                FADE IN:

                /* Fountainizer: Characters

                EDWARD
                Gender: male
                */
                """);

        assertEquals("FADE IN:", split.script());
        assertEquals(Map.of(), split.entries());
        assertEquals("male", split.details().get("EDWARD").gender());
    }

    @Test
    void keepsEntriesItDoesNotKnowWithTheirLines() {
        String block = """
                /* Fountainizer
                Options: no title page
                Later Thing:
                   one
                   two
                */
                """;

        FountainizerBlock.Split split = FountainizerBlock.split(block);

        assertEquals("one\ntwo", split.entries().get("Later Thing"));
        assertEquals(Map.of(), split.details());
        assertEquals(block, FountainizerBlock.write(split.entries(), List.of()));
    }
}
