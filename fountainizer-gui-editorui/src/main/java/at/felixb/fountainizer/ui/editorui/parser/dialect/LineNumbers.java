package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The numbers of the lines of a script: the scenes, the takes, and the paragraphs of action, transitions, centered
 * text and lyrics outside dialogue. Every kind counts from 1 on its own. A paragraph counts once, its number stands at
 * its first line; lines of the same kind one after the other, without an empty line between them, are one paragraph,
 * as are the lines of one song. Notes do not break a paragraph.
 * <p>
 * A scene with a number written in its heading ({@code #12A#}) has that number. The others count on from the last
 * number that starts with digits: after {@code 12A} comes 13; numbers that do not start with digits ({@code I-1-A})
 * are passed over. A take, the line of its character, has its take number.
 */
final class LineNumbers {

    /** The kinds of lines that are counted by paragraph. */
    private static final Set<LineType> PARAGRAPHS = Set.of(LineType.ACTION, LineType.TRANSITION, LineType.CENTERED,
            LineType.LYRICS);

    private LineNumbers() {
    }

    /** Numbers the lines of the body of {@code content}; {@code takes} has the take number of every character line. */
    static void number(Content content, Map<Line, Integer> takes, Numbering numbering) {
        Map<LineType, Integer> counts = new EnumMap<>(LineType.class);
        int scenes = 0;
        OptionalInt lastDigits = OptionalInt.empty(); // the start of the last scene number that starts with digits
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
                int take = takes.get(line);
                numbering.setTakeNumber(line, take);
                numbering.setNumber(line, Integer.toString(take));
            } else if (type == LineType.HEADING) {
                scenes++;
                Optional<String> written = line.getSceneNumber();
                String number = written.orElse(Integer.toString(
                        lastDigits.isPresent() ? lastDigits.getAsInt() + 1 : scenes));
                OptionalInt digits = leadingNumber(number);
                if (digits.isPresent()) {
                    lastDigits = digits;
                }
                numbering.setNumber(line, number);
            } else if (PARAGRAPHS.contains(type) && previous != type && !(type == LineType.LYRICS && inDialogue)) {
                numbering.setNumber(line, Integer.toString(counts.merge(type, 1, Integer::sum)));
            }
            previous = type;
        }
    }

    /** The number {@code number} starts with, of at most nine digits; empty if it starts with none. */
    private static OptionalInt leadingNumber(String number) {
        int end = 0;
        while (end < number.length() && end < 9 && Character.isDigit(number.charAt(end))) {
            end++;
        }
        return end == 0 ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(number.substring(0, end)));
    }
}
