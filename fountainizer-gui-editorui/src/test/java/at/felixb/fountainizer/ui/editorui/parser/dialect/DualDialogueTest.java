package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** In the Fountainizer dialect, a character with definitions can be the second of a dual dialogue. */
class DualDialogueTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text).content();
    }

    private static List<Boolean> dual(Content c) {
        List<Boolean> flags = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            flags.add(c.get(i).isDualDialogue());
        }
        return flags;
    }

    @Test
    void aCharacterWithDefinitionsCanBeTheSecondOfAPair() {
        Content c = parse("BRICK\nA.\n\nROBERT = ROB ^\nB.");
        assertEquals(List.of(true, true, false, true, true), dual(c));
        assertEquals("ROBERT", c.get(3).getText());
    }
}
