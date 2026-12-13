package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import javafx.scene.paint.Color;

import java.util.Collection;
import java.util.Locale;
import java.util.TreeMap;

/** The stylesheet of the marks in the text: a rule for each style of mark in use. */
final class TextMarkStyles {

    /** How much of the color of a background mark shows; the rest is the background of the editor. */
    private static final double BACKGROUND_OPACITY = 0.35;

    private TextMarkStyles() {
    }

    /**
     * The rules for {@code styles}. Lines under the text take the color as it is, so a color of the palette follows
     * the palette; a background is drawn see-through, so its color is taken from {@code palette}.
     */
    static String css(Collection<TextMarkStyle> styles, Palette palette) {
        TreeMap<String, String> rules = new TreeMap<>(); // by style class, so the same styles give the same text
        for (TextMarkStyle style : styles) {
            String properties = switch (style.kind()) {
                case WAVY -> "-rtfx-underline-color: " + style.color()
                        + "; -rtfx-underline-width: 1; -rtfx-underline-wave-radius: 1.5;";
                case UNDERLINE -> "-rtfx-underline-color: " + style.color()
                        + "; -rtfx-underline-width: 1.5; -rtfx-underline-wave-radius: 0;";
                case BACKGROUND -> "-rtfx-background-color: " + seeThrough(color(style.color(), palette)) + ";";
            };
            rules.put(style.styleClass(), properties);
        }
        StringBuilder css = new StringBuilder();
        rules.forEach((styleClass, properties) -> css.append('.').append(styleClass).append(" { ")
                .append(properties).append(" }\n"));
        return css.toString();
    }

    /** {@code color}, a looked-up color of the palette or a fixed one, as it is in {@code palette}. */
    private static Color color(String color, Palette palette) {
        return PaletteRole.ofCssName(color).map(palette::color).orElseGet(() -> Color.web(color));
    }

    private static String seeThrough(Color color) {
        return String.format(Locale.ROOT, "rgba(%d, %d, %d, %.2f)", Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255), Math.round(color.getBlue() * 255), BACKGROUND_OPACITY);
    }
}
