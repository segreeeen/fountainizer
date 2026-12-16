package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/**
 * In the Fountainizer dialect, a name a character line already gave is a character also without Fountain's
 * conditions, but right after a character or its parenthetical it is dialogue.
 */
class KnownNameTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text).content();
    }

    @Test
    void knownNameRightAfterItsCharacterIsDialogue() {
        Content c = parse("Some action.\n\nFELIX\nFELIX\n");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals(LineType.DIALOGUE, c.get(3).getLineType(), "Felix says his name: one take, not two");
    }

    @Test
    void knownNameAfterAParentheticalIsDialogue() {
        Content c = parse("Some action.\n\nFELIX\n(quietly)\nFELIX\n");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals(LineType.PARENTHETICAL, c.get(3).getLineType());
        assertEquals(LineType.DIALOGUE, c.get(4).getLineType());
    }

    @Test
    void knownNameAfterDialogueIsStillACharacter() {
        Content c = parse("Some action.\n\nFELIX\nHi.\n\nANNA\nHo.\nFELIX\nNa?\n");
        assertEquals(LineType.CHARACTER, c.get(7).getLineType(), "known names keep starting a take after dialogue");
    }
}
