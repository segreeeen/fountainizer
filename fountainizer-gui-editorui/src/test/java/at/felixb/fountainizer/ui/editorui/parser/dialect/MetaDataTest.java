package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Counters and character/scene data the parser collects besides the lines themselves. */
class MetaDataTest {

    private static ParserResult parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text);
    }

    private static Map<String, CharacterInfo> characters(ParserResult r) {
        return r.metaData().getCharacters().stream().collect(Collectors.toMap(CharacterInfo::getName, c -> c));
    }

    @Test
    void headingTypes() {
        Content c = parse("INT. HOUSE - DAY\n\nEXT. GARDEN - DAY\n\nEST. CITY\n\nINT./EXT. CAR - MOVING\n\n"
                + "I./E. BOAT\n\n.FLASHBACK\n\nAction.").content();
        assertEquals(HeadingType.INT, c.get(0).getHeadingType());
        assertEquals(HeadingType.EXT, c.get(2).getHeadingType());
        assertEquals(HeadingType.EST, c.get(4).getHeadingType());
        assertEquals(HeadingType.INT_EXT, c.get(6).getHeadingType());
        assertEquals(HeadingType.INT_EXT, c.get(8).getHeadingType());
        assertEquals(HeadingType.CUSTOM, c.get(10).getHeadingType());
        assertNull(c.get(12).getHeadingType());
    }

    @Test
    void firstAndLastTakeAreTakeNumbers() {
        ParserResult r = parse("Action.\n\nALICE\nOne.\n\nBOB\nTwo.\n\nALICE\nThree.\n\nCAROL\nFour.");
        Map<String, CharacterInfo> chars = characters(r);
        assertEquals(1, chars.get("alice").getFirstTake());
        assertEquals(3, chars.get("alice").getLastTake());
        assertEquals(2, chars.get("bob").getFirstTake());
        assertEquals(2, chars.get("bob").getLastTake());
        assertEquals(4, chars.get("carol").getFirstTake());
        assertEquals(4, chars.get("carol").getLastTake());
    }

    @Test
    void groupLineIsOneTakeButCountsForEverySpeaker() {
        // takes: ALICE 1, ALICE + BOB 2 (both), BOB 3
        ParserResult r = parse("Action.\n\nALICE\nOne.\n\nALICE + BOB\nTogether.\n\nBOB\nAlone.");
        Content c = r.content();
        Map<String, CharacterInfo> chars = characters(r);
        assertEquals(LineType.CHARACTER, c.get(5).getLineType());
        assertEquals(1, c.get(2).getLineTypeNumber());
        assertEquals(2, c.get(5).getLineTypeNumber());
        assertEquals(3, c.get(8).getLineTypeNumber());
        assertEquals(3, r.metaData().getCharacterLines());

        assertEquals(2, chars.get("alice").getTakes());
        assertEquals(1, chars.get("alice").getFirstTake());
        assertEquals(2, chars.get("alice").getLastTake());
        assertEquals(2, chars.get("bob").getTakes());
        assertEquals(2, chars.get("bob").getFirstTake());
        assertEquals(3, chars.get("bob").getLastTake());
    }

    @Test
    void abbreviationCountsForItsCharacter() {
        ParserResult r = parse("Action.\n\nROBERT = ROB\nHi.\n\nALICE\nHey.\n\nROB\nBye.");
        CharacterInfo robert = characters(r).get("robert");
        assertEquals(1, robert.getFirstTake());
        assertEquals(3, robert.getLastTake());
    }

    /** The block at the end of a script that sorts its characters by takes. */
    private static final String BY_TAKES = "\n\n/* Fountainizer\nOptions: characters by takes\n*/\n";

    @Test
    void sortByTakeCountPutsMostTakesFirst() {
        ParserResult r = parse(
                "Action.\n\nBOB\nA.\n\nCAROL\nB.\n\nALICE\nC.\n\nCAROL\nD.\n\nALICE\nE.\n\nCAROL\nF." + BY_TAKES);
        // carol 3, then alice and bob by name (alice 2, bob 1)
        assertEquals(List.of("carol", "alice", "bob"),
                r.metaData().getCharacters().stream().map(CharacterInfo::getName).toList());
    }

    @Test
    void equalTakeCountsAreSortedByName() {
        ParserResult r = parse("Action.\n\nZOE\nA.\n\nANNA\nB.\n\nMIA\nC." + BY_TAKES);
        assertEquals(List.of("anna", "mia", "zoe"),
                r.metaData().getCharacters().stream().map(CharacterInfo::getName).toList());
    }

    @Test
    void emptyLinesAreCounted() {
        ParserResult r = parse("Action.\n\nMore action.\n\n\nEven more.");
        assertEquals(3, r.metaData().getEmpty());
    }

    @Test
    void noCharactersGivesEmptyList() {
        ParserResult r = parse("Just action.");
        assertNotNull(r.metaData().getCharacters());
        assertTrue(r.metaData().getCharacters().isEmpty());
    }
}
