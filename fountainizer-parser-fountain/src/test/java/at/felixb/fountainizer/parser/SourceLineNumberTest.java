package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** {@link Line#getLineNr()} is the 0-based line in the original text: getLineNr() + 1 is the line in the editor. */
class SourceLineNumberTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(new TestOptions()).parse(text).content();
    }

    /** The source line (0-based) of the first line with this text. */
    private static int lineNrOf(Content c, String text) {
        for (Line l : c) {
            if (text.equals(l.getText())) {
                return l.getLineNr();
            }
        }
        throw new AssertionError("no line " + text);
    }

    @Test
    void plainText() {
        Content c = parse("INT. HOUSE - DAY\n\nAction.");
        assertEquals(0, lineNrOf(c, "INT. HOUSE - DAY"));
        assertEquals(2, lineNrOf(c, "Action."));
    }

    @Test
    void emptyLinesAtTheStartAreCounted() {
        Content c = parse("\n\n\nINT. HOUSE - DAY\n\nAction.");
        assertEquals(3, lineNrOf(c, "INT. HOUSE - DAY"));
        assertEquals(5, lineNrOf(c, "Action."));
        assertEquals(LineType.HEADING, c.get(0).getLineType());
    }

    @Test
    void multiLineBlockCommentKeepsItsLines() {
        Content c = parse("Action.\n\n/* a comment\nover\nthree lines */\n\nALICE\nHello.");
        assertEquals(6, lineNrOf(c, "ALICE"));
        assertEquals(7, lineNrOf(c, "Hello."));
        List<LineType> types = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            types.add(c.get(i).getLineType());
        }
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.COMMENT, LineType.COMMENT, LineType.COMMENT,
                LineType.EMPTY, LineType.CHARACTER, LineType.DIALOGUE), types);
    }

    @Test
    void multiLineCommentBetweenCharacterAndDialogueIsInvisible() {
        Content c = parse("Action.\n\nALICE\n/* a note\nover two lines */\nHello.");
        assertEquals(LineType.CHARACTER, c.get(2).getLineType());
        assertEquals(LineType.DIALOGUE, c.get(5).getLineType());
        assertEquals(5, c.get(5).getLineNr());
    }

    @Test
    void multiLineCommentInsideTextSplitsTheLine() {
        // the line break inside the comment stays: these are two lines, as in the file
        Content c = parse("Action.\n\nHello /* a\nb */ there.");
        assertEquals(2, lineNrOf(c, "Hello"));
        assertEquals(3, lineNrOf(c, "there."));
    }

    @Test
    void windowsLineEndings() {
        Content c = parse("\r\nINT. HOUSE - DAY\r\n\r\n/* a\r\nb */\r\nAction.");
        assertEquals(1, lineNrOf(c, "INT. HOUSE - DAY"));
        assertEquals(5, lineNrOf(c, "Action."));
    }

    @Test
    void titlePageLinesKeepTheirLines() {
        Content c = parse("\nTitle: My Script\nAuthor: Me\n\nINT. HOUSE - DAY");
        assertEquals(1, c.getTitlepageLines().get(LineType.TITLEPAGE_TITLE).get(0).getLineNr());
        assertEquals(4, c.get(0).getLineNr());
        assertEquals(LineType.HEADING, c.get(0).getLineType());
    }

    @Test
    void neighborsAreFoundWithAnOffset() {
        Content c = parse("\n\nAction.\n\nALICE\nHello.");
        Line alice = c.get(2);
        assertEquals(LineType.CHARACTER, alice.getLineType());
        assertEquals("Hello.", alice.getNext().getText());
        assertEquals(LineType.EMPTY, alice.getPrev().getLineType());
    }
}
