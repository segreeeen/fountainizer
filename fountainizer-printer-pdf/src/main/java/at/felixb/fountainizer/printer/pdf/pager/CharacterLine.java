package at.felixb.fountainizer.printer.pdf.pager;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;

import at.felixb.fountainizer.core.api.types.Rgb;

/**
 * The names in the line over a dialogue: {@code "ROBERT (V.O.)"} names ROBERT, {@code "ALICE + BOB"} names ALICE and
 * BOB. Names are compared without their extension and case.
 */
final class CharacterLine {

    /**
     * A name in the line.
     *
     * @param name  the name without its extension, as written
     * @param start where it begins in the line, with its extension
     * @param end   where it ends in the line, after its extension
     */
    record Speaker(String name, int start, int end) {
    }

    private CharacterLine() {
    }

    /** The names in {@code line}, in their order; none for null. Empty pieces between two {@code +} are left out. */
    static List<Speaker> speakers(String line) {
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

    /**
     * {@code colours} by their names as {@link #colourOf} looks them up: once for a whole script, not for every line.
     * Of two names that differ only in case, the first counts.
     */
    static Map<String, Rgb> byName(Map<String, Rgb> colours) {
        Map<String, Rgb> byName = new HashMap<>();
        colours.forEach((name, colour) -> byName.putIfAbsent(key(name), colour));
        return byName;
    }

    /** The colour of {@code name} in colours made by {@link #byName}, compared without case. */
    static Optional<Rgb> colourOf(String name, Map<String, Rgb> byName) {
        return Optional.ofNullable(byName.get(key(name)));
    }

    private static String key(String name) {
        return name.strip().toUpperCase(Locale.ROOT);
    }
}
