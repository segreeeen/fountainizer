package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Lines that only contain comments are typed COMMENT and are invisible to their neighbors. */
class CommentLineTest {

    // Note: the first line of a script can currently never be a heading or character (it has no previous empty
    // line), so the scripts below start with an action line and an empty line.

    private static Content parse(String text) {
        return FountainParserFactory.create(new Options() {}).parse(text).content();
    }

    private static List<LineType> bodyTypes(Content c) {
        List<LineType> types = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            types.add(c.get(i).getLineType());
        }
        return types;
    }

    private static List<String> title(Content c, LineType type) {
        return c.getTitlepageLines().getOrDefault(type, List.of()).stream().map(Line::getText).toList();
    }

    @Test
    void commentOnlyLineDoesNotEndDialogue() {
        Content c = parse("Some action.\n\nALICE\n/* a note */\nHello.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.CHARACTER, LineType.COMMENT, LineType.DIALOGUE),
                bodyTypes(c));
    }

    @Test
    void multiLineCommentBecomesOneCommentLine() {
        Content c = parse("Some action.\n\nALICE\n/* a note\n   over two lines */\nHello.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.CHARACTER, LineType.COMMENT, LineType.DIALOGUE),
                bodyTypes(c));
    }

    @Test
    void commentBetweenEmptyLineAndCharacterKeepsCharacter() {
        Content c = parse("Some action.\n\n/* a note */\nBOB\nHi.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.COMMENT, LineType.CHARACTER, LineType.DIALOGUE),
                bodyTypes(c));
    }

    @Test
    void commentDoesNotReplaceTheEmptyLineACharacterNeeds() {
        // No empty line before BOB: a comment-only line must not act as one.
        Content c = parse("Some action.\n/* a note */\nBOB\nHi.");
        assertEquals(LineType.ACTION, c.get(2).getLineType());
    }

    @Test
    void commentInsideTitlePageDoesNotEndIt() {
        Content c = parse("Title: My Script\n/* a note */\nAuthor: Me\n\nINT. HOUSE - DAY");
        assertEquals(List.of("My Script"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(List.of("Me"), title(c, LineType.TITLEPAGE_CENTERED));
        assertEquals(LineType.HEADING, c.get(0).getLineType());
    }

    @Test
    void commentBeforeTitlePageDoesNotPreventIt() {
        Content c = parse("/* a note */\nTitle: My Script\n\nINT. HOUSE - DAY");
        assertEquals(List.of("My Script"), title(c, LineType.TITLEPAGE_TITLE));
        assertEquals(LineType.HEADING, c.get(0).getLineType());
    }

    @Test
    void lineWithTextAndCommentIsNotACommentLine() {
        Content c = parse("Some action.\n\nALICE\nHello /* note */ there.");
        assertEquals(LineType.DIALOGUE, c.get(3).getLineType());
        assertEquals("Hello there.", c.get(3).getText());
    }
}
