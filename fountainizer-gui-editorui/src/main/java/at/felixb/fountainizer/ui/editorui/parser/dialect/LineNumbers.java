package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Set;

/**
 * The numbers of the lines of a script: the scenes, the takes, and the paragraphs of action, transitions, centered
 * text and lyrics outside dialogue. Every kind counts from 1 on its own. A paragraph counts once, its number stands at
 * its first line; lines of the same kind one after the other, without an empty line between them, are one paragraph,
 * as are the lines of one song. Notes do not break a paragraph.
 * <p>
 * A scene with a number written in its heading ({@code #12A#}) has that number. The others have their place among
 * the scenes of the script, counted from 1; written numbers do not change this count, so the fourth scene is 4 even
 * if the third has {@code #1#} or {@code #12A#}. A take, the line of its character, has its take number.
 */
final class LineNumbers {

    /** The kinds of lines that are counted by paragraph. */
    private static final Set<LineType> PARAGRAPHS = Set.of(LineType.ACTION, LineType.TRANSITION, LineType.CENTERED,
            LineType.LYRICS);

    private LineNumbers() {
    }

    /**
     * Gives the lines of the body of {@code content} the numbers printed beside them; {@code takes} has the take
     * number of every character line.
     */
    static void number(Content content, Map<Line, Integer> takes, Numbering numbering) {
        Map<LineType, Integer> counts = new EnumMap<>(LineType.class);
        int scenes = 0;
        LineType previous = null; // the type of the line before, notes passed over
        boolean inDialogue = false;
        for (int i = 0; i < content.getLineCount(); i++) {
            Line line = content.get(i);
            LineType type = line.getLineType();
            if (type == LineType.COMMENT) {
                continue;
            }
            if (type == LineType.CHARACTER) {
                inDialogue = true;
            } else if (type != LineType.DIALOGUE && type != LineType.PARENTHETICAL && type != LineType.LYRICS) {
                inDialogue = false;
            }
            if (type == LineType.CHARACTER) {
                numbering.setNumber(line, Integer.toString(takes.get(line)));
            } else if (type == LineType.HEADING) {
                scenes++;
                numbering.setNumber(line, line.getSceneNumber().orElse(Integer.toString(scenes)));
            } else if (PARAGRAPHS.contains(type) && previous != type && !(type == LineType.LYRICS && inDialogue)) {
                numbering.setNumber(line, Integer.toString(counts.merge(type, 1, Integer::sum)));
            }
            previous = type;
        }
    }
}
