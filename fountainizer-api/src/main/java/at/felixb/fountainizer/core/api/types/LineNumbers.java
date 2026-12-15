package at.felixb.fountainizer.core.api.types;

import at.felixb.fountainizer.core.api.parser.Line;

import java.util.EnumMap;
import java.util.IdentityHashMap;
import java.util.Map;
import java.util.Optional;
import java.util.OptionalInt;
import java.util.Set;

/**
 * The numbers printed beside the lines of a script: of its scenes, and of the paragraphs of action, transitions,
 * centered text and lyrics outside dialogue. Every kind counts from 1 on its own. A paragraph counts once, its number
 * stands beside its first line; lines of the same kind one after the other, without an empty line between them, are
 * one paragraph, as are the lines of one song. Notes do not break a paragraph.
 * <p>
 * A scene with a number written in its heading ({@code #12A#}) has that number, whether scenes are numbered or not.
 * The others, if scenes are numbered, count on from the last number that starts with digits: after {@code 12A} comes
 * 13; numbers that do not start with digits ({@code I-1-A}) are passed over. A take, the line of its character,
 * has the number the parser gave it ({@link Line#getLineTypeNumber()}).
 */
public final class LineNumbers {

    /** The kinds of lines this class counts; the takes ({@link LineType#CHARACTER}) are counted by the parser. */
    public static final Set<LineType> COUNTED = Set.of(LineType.HEADING, LineType.ACTION, LineType.TRANSITION,
            LineType.CENTERED, LineType.LYRICS);

    private final Map<Line, String> numbers;

    private LineNumbers(Map<Line, String> numbers) {
        this.numbers = numbers;
    }

    /**
     * The numbers of the lines of {@code content}.
     *
     * @param content  the lines of the script, in their order
     * @param numbered the kinds of lines to number; the scenes with a written number have it in any case
     */
    public static LineNumbers of(Iterable<Line> content, Set<LineType> numbered) {
        Map<Line, String> numbers = new IdentityHashMap<>();
        Map<LineType, Integer> counts = new EnumMap<>(LineType.class);
        int scenes = 0;
        OptionalInt lastDigits = OptionalInt.empty(); // the start of the last scene number that starts with digits
        Line before = null; // the line before, notes passed over
        LineType dialogue = null; // the kind of the line that opened the dialogue the lines are in, if any
        for (Line line : content) {
            LineType type = line.getLineType();
            if (type == LineType.COMMENT) {
                continue;
            }
            LineType previous = before == null ? null : before.getLineType();
            if (type == LineType.CHARACTER) {
                dialogue = type;
            } else if (type != LineType.DIALOGUE && type != LineType.PARENTHETICAL && type != LineType.LYRICS) {
                dialogue = null;
            }
            if (type == LineType.CHARACTER && numbered.contains(type)) {
                numbers.put(line, Integer.toString(line.getLineTypeNumber()));
            } else if (type == LineType.HEADING) {
                scenes++;
                Optional<String> written = line.getSceneNumber();
                String number = written.orElse(Integer.toString(
                        lastDigits.isPresent() ? lastDigits.getAsInt() + 1 : scenes));
                OptionalInt digits = leadingNumber(number);
                if (digits.isPresent()) {
                    lastDigits = digits;
                }
                if (written.isPresent() || numbered.contains(LineType.HEADING)) {
                    numbers.put(line, number);
                }
            } else if (COUNTED.contains(type) && numbered.contains(type) && previous != type
                    && !(type == LineType.LYRICS && dialogue != null)) {
                int count = counts.merge(type, 1, Integer::sum);
                numbers.put(line, Integer.toString(count));
            }
            before = line;
        }
        return new LineNumbers(numbers);
    }

    private static OptionalInt leadingNumber(String number) {
        int end = 0;
        while (end < number.length() && end < 9 && Character.isDigit(number.charAt(end))) {
            end++;
        }
        return end == 0 ? OptionalInt.empty() : OptionalInt.of(Integer.parseInt(number.substring(0, end)));
    }

    /** The number printed beside {@code line}, the same object as in the content; empty if it has none. */
    public Optional<String> of(Line line) {
        return Optional.ofNullable(numbers.get(line));
    }
}
