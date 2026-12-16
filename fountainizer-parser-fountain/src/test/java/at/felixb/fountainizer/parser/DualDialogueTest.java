package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** "NAME ^" makes this and the previous character block a dual dialogue (https://fountain.io/syntax#dual-dialogue). */
class DualDialogueTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new TestOptions()).parse(text).content();
    }

    private static List<Boolean> dual(Content c) {
        List<Boolean> flags = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            flags.add(c.get(i).isDualDialogue());
        }
        return flags;
    }

    @Test
    void bothBlocksAreMarked() {
        Content c = parse("Some action.\n\nBRICK\n(angry)\nScrew retirement.\n\nSTEEL ^\nScrew retirement.\n\nMore action.");
        // action, empty, BRICK, (angry), dialogue, empty, STEEL, dialogue, empty, action
        assertEquals(List.of(false, false, true, true, true, false, true, true, false, false), dual(c));
        assertEquals("STEEL", c.get(6).getText());
    }

    @Test
    void caretWithoutPrecedingBlockIsNoPair() {
        Content c = parse("Some action.\n\nSTEEL ^\nHello.");
        assertEquals(List.of(false, false, false, false), dual(c));
        assertEquals("STEEL", c.get(2).getText());
    }

    @Test
    void blocksBeforeThePairAreNotMarked() {
        Content c = parse("Some action.\n\nALICE\nHi.\n\nSome action.\n\nBRICK\nA.\n\nSTEEL ^\nB.");
        assertEquals(List.of(false, false, false, false, false, false, false, true, true, false, true, true), dual(c));
    }

    @Test
    void aCharacterWithDefinitionsCanBeTheSecondOfAPair() {
        Content c = parse("BRICK\nA.\n\nROBERT = ROB ^\nB.");
        assertEquals(List.of(true, true, false, true, true), dual(c));
        assertEquals("ROBERT", c.get(3).getText());
    }
}
