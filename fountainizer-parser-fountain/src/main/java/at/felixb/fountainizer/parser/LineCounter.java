package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.types.LineType;

import java.util.EnumMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * Gives the lines of a parsed script their numbers ({@link ParserLine#getNumber()}): the scenes, the takes, and the
 * paragraphs of action, transitions, centered text and lyrics outside dialogue. Every kind counts from 1 on its own,
 * whatever else is numbered. A paragraph counts once, its number stands at its first line; lines of the same kind one
 * after the other, without an empty line between them, are one paragraph, as are the lines of one song. Notes do not
 * break a paragraph.
 * <p>
 * A scene with a number written in its heading ({@code #12A#}) has that number. The others count on from the last
 * number that starts with digits: after {@code 12A} comes 13; numbers that do not start with digits ({@code I-1-A})
 * are passed over. A take, the line of its character, has its take number ({@link ParserLine#getLineTypeNumber()}).
 */
final class LineCounter {

    /** The kinds of lines that are counted by paragraph. */
    private static final Set<LineType> PARAGRAPHS = Set.of(LineType.ACTION, LineType.TRANSITION, LineType.CENTERED,
            LineType.LYRICS);

    private LineCounter() {
    }

    /** Numbers the lines of {@code content}; it runs last, when no line changes its type any more. */
    static void count(ParserContent content) {
        Map<LineType, Integer> counts = new EnumMap<>(LineType.class);
        int scenes = 0;
        OptionalInt lastDigits = OptionalInt.empty(); // the start of the last scene number that starts with digits
        ParserLine before = null; // the line before, notes passed over
        boolean inDialogue = false;
        for (int i = 0; i < content.getLineCount(); i++) {
            ParserLine line = (ParserLine) content.get(i);
            LineType type = line.getLineType();
            if (type == LineType.COMMENT) {
                continue;
            }
            LineType previous = before == null ? null : before.getLineType();
            if (type == LineType.CHARACTER) {
                inDialogue = true;
            } else if (type != LineType.DIALOGUE && type != LineType.PARENTHETICAL && type != LineType.LYRICS) {
                inDialogue = false;
            }
            if (type == LineType.CHARACTER) {
                line.setNumber(Integer.toString(line.getLineTypeNumber()));
            } else if (type == LineType.HEADING) {
                scenes++;
                Optional<String> written = line.getSceneNumber();
                String number = written.orElse(Integer.toString(
                        lastDigits.isPresent() ? lastDigits.getAsInt() + 1 : scenes));
                OptionalInt digits = leadingNumber(number);
                if (digits.isPresent()) {
                    lastDigits = digits;
                }
                line.setNumber(number);
            } else if (PARAGRAPHS.contains(type) && previous != type && !(type == LineType.LYRICS && inDialogue)) {
                line.setNumber(Integer.toString(counts.merge(type, 1, Integer::sum)));
            }
            before = line;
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
