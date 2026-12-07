package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Notes ([[ … ]]) are for the writer and not printed, like boneyard. */
class NoteTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new Options() {}).parse(text).content();
    }

    private static List<LineType> types(Content c) {
        List<LineType> types = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            types.add(c.get(i).getLineType());
        }
        return types;
    }

    @Test
    void noteInALineIsTakenOut() {
        Content c = parse("Anna geht. [[hier kürzen]] Sie bleibt stehen.");
        assertEquals("Anna geht. Sie bleibt stehen.", c.get(0).getText());
    }

    @Test
    void lineWithOnlyANoteIsAComment() {
        Content c = parse("Some action.\n\nALICE\n[[louder?]]\nHello.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.CHARACTER, LineType.COMMENT, LineType.DIALOGUE),
                types(c));
        assertEquals("Hello.", c.get(4).getText());
    }

    @Test
    void noteOverTwoLinesKeepsTheLineNumbers() {
        Content c = parse("Some action. [[a note\nover two lines]]\n\nMore action.");
        assertEquals("Some action.", c.get(0).getText());
        assertEquals(LineType.COMMENT, c.get(1).getLineType());
        assertEquals(3, c.get(3).getLineNr());
        assertEquals("More action.", c.get(3).getText());
    }

    @Test
    void anEmptyLineEndsWhatCouldBeANote() {
        // an unclosed [[ stays text, it does not hide the script up to a later ]]
        Content c = parse("Action [[ without end.\n\nMore action. [[a note]]");
        assertEquals("Action [[ without end.", c.get(0).getText());
        assertEquals("More action.", c.get(2).getText());
    }
}
