package at.hsol.fountainizer.plugin.component;

import java.util.Locale;
import java.util.Objects;
import java.util.Optional;

/**
 * A color (spec 7.8): one of the palette, which changes with it, or a fixed one, such as the color of a person.
 * Prefer the colors of the palette: they fit the light and the dark palettes alike.
 */
public final class Color {

    /** The text of the panes and menus. */
    public static final Color TEXT = new Color("ui-text", 0);
    /** The accent color of the palette, as on the default button. */
    public static final Color ACCENT = new Color("accent", 0);
    /** The background of the window. */
    public static final Color BACKGROUND = new Color("window-background", 0);
    /** The background of the editor. */
    public static final Color EDITOR_BACKGROUND = new Color("editor-background", 0);
    /** The text of the editor. */
    public static final Color EDITOR_TEXT = new Color("editor-text", 0);
    /** The color of scene headings in the editor. */
    public static final Color HEADING = new Color("heading", 0);
    /** The color of character names in the editor. */
    public static final Color CHARACTER = new Color("character", 0);
    /** The color of dialogue in the editor. */
    public static final Color DIALOGUE = new Color("dialogue", 0);
    /** The color of transitions in the editor. */
    public static final Color TRANSITION = new Color("transition", 0);
    /** The color of notes and comments in the editor. */
    public static final Color COMMENT = new Color("comment", 0);

    /** The role in the palette, or null for a fixed color. */
    private final String role;
    /** For a fixed color: 0xRRGGBB. */
    private final int rgb;

    private Color(String role, int rgb) {
        this.role = role;
        this.rgb = rgb;
    }

    /**
     * A fixed color.
     *
     * @throws IllegalArgumentException if a part is not from 0 to 255
     */
    public static Color rgb(int red, int green, int blue) {
        for (int part : new int[] {red, green, blue}) {
            if (part < 0 || part > 255) {
                throw new IllegalArgumentException("A part of a color is from 0 to 255, not " + part);
            }
        }
        return new Color(null, red << 16 | green << 8 | blue);
    }

    /**
     * A fixed color from its hex notation, such as {@code #3a7bd5}.
     *
     * @throws IllegalArgumentException if {@code hex} is not {@code #} and six hex digits
     */
    public static Color hex(String hex) {
        if (!Objects.requireNonNull(hex).matches("#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("A color is # and six hex digits, not " + hex);
        }
        return new Color(null, Integer.parseInt(hex.substring(1), 16));
    }

    /** For the editor: the name of the role in the palette, such as {@code accent}; empty for a fixed color. */
    public Optional<String> paletteRole() {
        return Optional.ofNullable(role);
    }

    /** A fixed color as {@code #rrggbb}; for one of the palette, the name of its role. */
    @Override
    public String toString() {
        return role != null ? role : String.format(Locale.ROOT, "#%06x", rgb);
    }

    @Override
    public boolean equals(Object other) {
        return other instanceof Color color && Objects.equals(role, color.role) && rgb == color.rgb;
    }

    @Override
    public int hashCode() {
        return Objects.hash(role, rgb);
    }
}
