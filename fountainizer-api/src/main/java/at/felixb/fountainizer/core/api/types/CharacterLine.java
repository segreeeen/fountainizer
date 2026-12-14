package at.felixb.fountainizer.core.api.types;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

/**
 * The names in the line over a dialogue: {@code "ROBERT (V.O.)"} names ROBERT, {@code "ALICE + BOB"} names ALICE and
 * BOB. Names are compared without their extension and case.
 */
public final class CharacterLine {

    /**
     * A name in the line.
     *
     * @param name  the name without its extension, as written
     * @param start where it begins in the line, with its extension
     * @param end   where it ends in the line, after its extension
     */
    public record Speaker(String name, int start, int end) {
    }

    private CharacterLine() {
    }

    /** The names in {@code line}, in their order; none for null. Empty pieces between two {@code +} are left out. */
    public static List<Speaker> speakers(String line) {
        List<Speaker> speakers = new ArrayList<>();
        if (line == null) {
            return speakers;
        }
        int from = 0;
        while (from <= line.length()) {
            int plus = line.indexOf('+', from);
            int to = plus < 0 ? line.length() : plus;
            int start = from;
            int end = to;
            while (start < end && Character.isWhitespace(line.charAt(start))) {
                start++;
            }
            while (end > start && Character.isWhitespace(line.charAt(end - 1))) {
                end--;
            }
            String piece = line.substring(start, end);
            int bracket = piece.indexOf('(');
            String name = (bracket > -1 ? piece.substring(0, bracket) : piece).strip();
            if (!name.isEmpty()) {
                speakers.add(new Speaker(name, start, end));
            }
            if (plus < 0) {
                break;
            }
            from = plus + 1;
        }
        return speakers;
    }

    /** True if {@code line} names {@code character}. */
    public static boolean names(String line, String character) {
        return character != null && speakers(line).stream().anyMatch(speaker -> same(speaker.name(), character));
    }

    /** The colour {@code colours} give {@code name}, compared without case. */
    public static Optional<Rgb> colourOf(String name, Map<String, Rgb> colours) {
        return colours.entrySet().stream().filter(entry -> same(entry.getKey(), name)).map(Map.Entry::getValue)
                .findFirst();
    }

    private static boolean same(String a, String b) {
        return a.strip().toUpperCase(Locale.ROOT).equals(b.strip().toUpperCase(Locale.ROOT));
    }
}
