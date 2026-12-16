package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.types.Rgb;

/** A colour for the tests of the printer; two are equal if their parts are. */
public record TestRgb(int red, int green, int blue) implements Rgb {

    /** The colour written as {@code #rrggbb}. */
    public static TestRgb of(String hex) {
        int value = Integer.parseInt(hex.substring(1), 16);
        return new TestRgb(value >> 16 & 0xff, value >> 8 & 0xff, value & 0xff);
    }
}
