package at.felixb.fountainizer.core.api.types;

import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A colour of the screen, each part from 0 to 255, as {@code #rrggbb} in text.
 *
 * @param red   the red part
 * @param green the green part
 * @param blue  the blue part
 */
public record Rgb(int red, int green, int blue) {

    /** The light red a character is marked with when only {@code Options#getCustomCharacter()} names it. */
    public static final Rgb LIGHT_RED = new Rgb(0xff, 0xcd, 0xd2);

    private static final Pattern HEX = Pattern.compile("#?([0-9a-fA-F]{2})([0-9a-fA-F]{2})([0-9a-fA-F]{2})");
    private static final int MAX = 255;

    public Rgb {
        if (red < 0 || red > MAX || green < 0 || green > MAX || blue < 0 || blue > MAX) {
            throw new IllegalArgumentException("A part of a colour is from 0 to 255: " + red + ", " + green + ", "
                    + blue);
        }
    }

    /**
     * The colour {@code text} writes as {@code #rrggbb}, the {@code #} may be left out.
     *
     * @throws IllegalArgumentException if {@code text} is not such a colour
     */
    public static Rgb of(String text) {
        Matcher matcher = HEX.matcher(text.strip());
        if (!matcher.matches()) {
            throw new IllegalArgumentException("Not a colour as #rrggbb: " + text);
        }
        return new Rgb(Integer.parseInt(matcher.group(1), 16), Integer.parseInt(matcher.group(2), 16),
                Integer.parseInt(matcher.group(3), 16));
    }

    /** This colour as {@code #rrggbb}, in small letters. */
    public String hex() {
        return String.format(Locale.ROOT, "#%02x%02x%02x", red, green, blue);
    }
}
