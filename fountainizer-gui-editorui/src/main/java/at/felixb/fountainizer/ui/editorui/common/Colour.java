package at.felixb.fountainizer.ui.editorui.common;

import at.felixb.fountainizer.core.api.types.Rgb;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A colour the editor hands to the printers, each part from 0 to 255, written as {@code #rrggbb} in settings and in
 * the options of a script.
 *
 * @param red   the red part
 * @param green the green part
 * @param blue  the blue part
 */
public record Colour(int red, int green, int blue) implements Rgb {

    private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{2})([0-9a-fA-F]{2})([0-9a-fA-F]{2})");
    private static final int MAX = 255;

    public Colour {
        if (red < 0 || red > MAX || green < 0 || green > MAX || blue < 0 || blue > MAX) {
            throw new IllegalArgumentException("A part of a colour is from 0 to 255: " + red + ", " + green + ", "
                    + blue);
        }
    }

    /**
     * The colour written as {@code #rrggbb} or {@code rrggbb}, in upper or lower case.
     *
     * @throws IllegalArgumentException if {@code text} is no such colour
     */
    public static Colour of(String text) {
        Matcher matcher = HEX.matcher(text.strip());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Not a colour as #rrggbb: " + text);
        }
        return new Colour(Integer.parseInt(matcher.group(1), 16), Integer.parseInt(matcher.group(2), 16),
                Integer.parseInt(matcher.group(3), 16));
    }

    /** {@code rgb} as {@code #rrggbb}, in lower case. */
    public static String hex(Rgb rgb) {
        return String.format(Locale.ROOT, "#%02x%02x%02x", rgb.red(), rgb.green(), rgb.blue());
    }
}
