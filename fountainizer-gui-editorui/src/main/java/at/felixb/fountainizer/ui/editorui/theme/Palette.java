package at.felixb.fountainizer.ui.editorui.theme;

import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import javafx.scene.paint.Color;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Properties;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The colors of the whole editor: one color for every {@link PaletteRole}.
 *
 * @param id       stays the same when the palette is renamed: a built-in name like {@code nord}, or
 *                 {@code custom-…} for one of the user's own
 * @param builtIn  comes with the editor and cannot be changed
 * @param template the built-in palette an own one was made from, for "reset to template"; null if none
 */
public record Palette(String id, String name, boolean builtIn, String template, Map<PaletteRole, Color> colors) {

    private static final String NAME = "name";
    private static final String TEMPLATE = "template";
    /** Window backgrounds darker than this make a dark palette: light text on dark controls. */
    private static final double DARK_BELOW = 0.5;
    private static final double BUTTON_LIGHTER = 0.08;
    private static final double BUTTON_DARKER = 0.03;
    /** How much of the text color the scroll bar thumb has, mixed into the window background. */
    private static final double SCROLL_THUMB_SHARE = 0.4;
    private static final double SCROLL_THUMB_HOVER_SHARE = 0.6;
    /**
     * A bit wider than Modena's scroll bars (0.25em). The thumb is at least one and a half times as long as the
     * bar is wide (ScrollBarSkin), so in a long script it gets longer too.
     */
    private static final String SCROLL_BAR_PADDING = "0.35em";
    private static final double FAINT_FOCUS_OPACITY = 0.2;
    private static final Color DARK_MID_TEXT = Color.web("#333333");
    /** WCAG contrast of normal text that reads without effort. */
    private static final double READABLE_CONTRAST = 4.5;
    /**
     * The hint in an empty text field: as far from the field's color towards its text as it takes to read it
     * without effort, starting from this share, so that it stays lighter than what is typed.
     */
    private static final double PROMPT_SHARE = 0.4;
    private static final double PROMPT_SHARE_STEP = 0.05;
    /** Around the pages of the previews: a little darker than the window. */
    private static final double PREVIEW_BRIGHTNESS = 0.85;

    public Palette {
        Objects.requireNonNull(id, "id");
        Objects.requireNonNull(name, "name");
        EnumMap<PaletteRole, Color> all = new EnumMap<>(PaletteRole.class);
        all.putAll(colors);
        Stream.of(PaletteRole.values()).forEach(role ->
                Objects.requireNonNull(all.get(role), () -> "The palette " + id + " has no color for " + role.key()));
        colors = Collections.unmodifiableMap(all);
    }

    public Color color(PaletteRole role) {
        return colors.get(role);
    }

    /** A copy with {@code role} in {@code color}. */
    Palette with(PaletteRole role, Color color) {
        EnumMap<PaletteRole, Color> changed = new EnumMap<>(colors);
        changed.put(role, color);
        return new Palette(id, name, builtIn, template, changed);
    }

    Palette named(String newName) {
        return new Palette(id, newName, builtIn, template, colors);
    }

    /** An own palette with these colors; it remembers the built-in palette it comes from. */
    Palette copy(String newId, String newName) {
        return new Palette(newId, newName, false, builtIn ? id : template, colors);
    }

    /** The colors of {@code other}, keeping id, name and template. */
    Palette withColorsOf(Palette other) {
        return new Palette(id, name, builtIn, template, other.colors);
    }

    /** What the pages of the previews lie on: the white paper on the window's color, a little darker. */
    public Color previewBackground() {
        return color(PaletteRole.WINDOW_BACKGROUND).deriveColor(0, 1, PREVIEW_BRIGHTNESS, 1);
    }

    /** The color of buttons (-fx-base): the window's color, a little lighter if dark, else darker. */
    Color base() {
        Color window = color(PaletteRole.WINDOW_BACKGROUND);
        return isDark() ? window.interpolate(Color.WHITE, BUTTON_LIGHTER)
                : window.interpolate(Color.BLACK, BUTTON_DARKER);
    }

    /**
     * The thumb of the scroll bars as the window shows them: flat.css comes after the palette's stylesheet and
     * draws it as derive(-fx-base, -22%), under the mouse -32%, on a clear track.
     */
    public Color scrollThumb(boolean hover) {
        return base().deriveColor(0, 1, hover ? 0.68 : 0.78, 1);
    }

    public boolean isDark() {
        return color(PaletteRole.WINDOW_BACKGROUND).getBrightness() < DARK_BELOW;
    }

    /**
     * Scroll bars: Modena draws them from the button color, which is close to the window background in every
     * palette, so the thumb could hardly be seen. Here the track is the window background and the thumb a mix of
     * window and text, stronger under the mouse and the accent color while dragged.
     */
    private static void appendScrollBars(StringBuilder css, Color window, Color text, Color accent) {
        String thumb = hex(window.interpolate(text, SCROLL_THUMB_SHARE));
        String hover = hex(window.interpolate(text, SCROLL_THUMB_HOVER_SHARE));
        css.append(".scroll-bar, .scroll-bar > .track, .scroll-bar > .track-background {\n")
                .append("    -fx-background-color: ").append(hex(window)).append(";\n")
                .append("    -fx-background-insets: 0;\n}\n")
                .append(".scroll-bar > .thumb {\n")
                .append("    -fx-background-color: ").append(thumb).append(";\n")
                .append("    -fx-background-insets: 2;\n")
                .append("    -fx-background-radius: 4;\n}\n")
                .append(".scroll-bar > .thumb:hover {\n    -fx-background-color: ").append(hover).append(";\n}\n")
                .append(".scroll-bar > .thumb:pressed {\n    -fx-background-color: ").append(hex(accent))
                .append(";\n}\n")
                .append(".scroll-bar > .increment-button, .scroll-bar > .decrement-button {\n")
                .append("    -fx-background-color: transparent;\n")
                .append("    -fx-padding: ").append(SCROLL_BAR_PADDING).append(";\n}\n")
                .append(".scroll-bar > .increment-button > .increment-arrow,")
                .append(" .scroll-bar > .decrement-button > .decrement-arrow {\n")
                .append("    -fx-background-color: ").append(thumb).append(";\n}\n")
                .append(".scroll-pane > .corner, .virtualized-scroll-pane > .corner {\n")
                .append("    -fx-background-color: ").append(hex(window)).append(";\n}\n");
    }

    /**
     * The stylesheet of the palette: every role as a looked-up color, and the colors of the JavaFX controls
     * (Modena) derived from it, so menus, tabs and dialogs take the palette too.
     */
    String css() {
        Color window = color(PaletteRole.WINDOW_BACKGROUND);
        Color text = color(PaletteRole.UI_TEXT);
        Color accent = color(PaletteRole.ACCENT);
        boolean dark = isDark();
        StringBuilder css = new StringBuilder(".root {\n");
        css.append(Stream.of(PaletteRole.values())
                .map(role -> "    " + role.cssName() + ": " + hex(color(role)) + ";\n")
                .collect(Collectors.joining()));
        Color buttons = base();
        css.append("    -fe-preview-background: ").append(hex(previewBackground())).append(";\n");
        css.append("    -fx-base: ").append(hex(buttons)).append(";\n")
                .append("    -fx-background: ").append(hex(window)).append(";\n")
                .append("    -fx-control-inner-background: ").append(hex(color(PaletteRole.EDITOR_BACKGROUND)))
                .append(";\n")
                .append("    -fx-accent: ").append(hex(accent)).append(";\n")
                .append("    -fx-focus-color: ").append(hex(accent)).append(";\n")
                .append("    -fx-faint-focus-color: ").append(rgba(accent, FAINT_FOCUS_OPACITY)).append(";\n")
                .append("    -fx-default-button: ").append(hex(accent)).append(";\n")
                .append("    -fx-dark-text-color: ").append(hex(darkText())).append(";\n")
                .append("    -fx-mid-text-color: ").append(hex(midText())).append(";\n")
                .append("    -fx-light-text-color: ").append(hex(lightText())).append(";\n")
                .append("    -fx-selection-bar-text: ").append(hex(textOnAccent())).append(";\n")
                .append("}\n")
                // the default button (OK) has the accent color: its text is chosen for it, not by brightness
                .append(".button:default {\n    -fx-text-fill: ").append(hex(textOnAccent())).append(";\n}\n")
                // Modena derives the hint from the field's color alone, which hardly stands out on it; focused, the
                // hint stays hidden as Modena has it
                .append(".text-input {\n    -fx-prompt-text-fill: ").append(hex(promptText())).append(";\n}\n");
        appendScrollBars(css, window, text, accent);
        return css.toString();
    }

    /*
     * Modena picks the text of a control by the brightness of its color: the light text on dark controls, the dark
     * text on bright ones and the "mid" text on the brightest. The palette's own text color goes where it belongs:
     * on light palettes it is dark, on dark ones light. On the accent the text is chosen by contrast instead
     * ({@link #textOnAccent()}): an accent can be bright and the palette's text gray.
     */

    Color lightText() {
        return isDark() ? color(PaletteRole.UI_TEXT) : Color.WHITE;
    }

    Color darkText() {
        return isDark() ? Color.BLACK : color(PaletteRole.UI_TEXT);
    }

    Color midText() {
        return isDark() ? DARK_MID_TEXT : color(PaletteRole.UI_TEXT);
    }

    /**
     * Text on the accent color (default button, selection in lists): the one of the palette's text and background
     * colors that stands out most, or black or white if neither is readable.
     */
    Color textOnAccent() {
        Color accent = color(PaletteRole.ACCENT);
        Color best = moreContrast(accent, color(PaletteRole.UI_TEXT), color(PaletteRole.EDITOR_BACKGROUND));
        return contrast(best, accent) >= READABLE_CONTRAST ? best : moreContrast(accent, Color.BLACK, Color.WHITE);
    }

    /**
     * The hint in an empty text field, such as "Search": between the field's color and its text, the first mix of
     * them that reads without effort, or the text itself if none does.
     */
    Color promptText() {
        Color field = color(PaletteRole.EDITOR_BACKGROUND);
        Color typed = moreContrast(field, lightText(), darkText());
        for (double share = PROMPT_SHARE; share < 1; share += PROMPT_SHARE_STEP) {
            Color mixed = field.interpolate(typed, share);
            if (contrast(mixed, field) >= READABLE_CONTRAST) {
                return mixed;
            }
        }
        return typed;
    }

    private static Color moreContrast(Color background, Color one, Color other) {
        return contrast(one, background) >= contrast(other, background) ? one : other;
    }

    /** WCAG contrast ratio of two colors, 1 to 21. */
    static double contrast(Color one, Color other) {
        double lighter = Math.max(luminance(one), luminance(other));
        double darker = Math.min(luminance(one), luminance(other));
        return (lighter + 0.05) / (darker + 0.05);
    }

    /** Relative luminance as WCAG defines it; the numbers are those of its formula. */
    private static double luminance(Color color) {
        return 0.2126 * linear(color.getRed()) + 0.7152 * linear(color.getGreen())
                + 0.0722 * linear(color.getBlue());
    }

    private static double linear(double channel) {
        return channel <= 0.03928 ? channel / 12.92 : Math.pow((channel + 0.055) / 1.055, 2.4);
    }

    /** {@code #1f4e8c}. */
    public static String hex(Color color) {
        return String.format(Locale.ROOT, "#%02x%02x%02x", channel(color.getRed()), channel(color.getGreen()),
                channel(color.getBlue()));
    }

    private static String rgba(Color color, double opacity) {
        return String.format(Locale.ROOT, "rgba(%d, %d, %d, %.2f)", channel(color.getRed()),
                channel(color.getGreen()), channel(color.getBlue()), opacity);
    }

    private static int channel(double value) {
        return (int) Math.round(value * 255);
    }

    /** {@code #1f4e8c} or {@code 1f4e8c}, case ignored; none if it is not a color in this form. */
    static Optional<Color> parseHex(String text) {
        return Optional.of(text.strip()).filter(hex -> hex.matches("#?\\p{XDigit}{6}"))
                .map(hex -> Color.web(hex.startsWith("#") ? hex : "#" + hex));
    }

    /** The palette as written to a file; the id is the file name. */
    Properties toProperties() {
        Properties properties = new Properties();
        properties.setProperty(NAME, name);
        if (template != null) {
            properties.setProperty(TEMPLATE, template);
        }
        colors.forEach((role, color) -> properties.setProperty(role.key(), hex(color)));
        return properties;
    }

    /**
     * Reads a palette. A color missing or not readable is taken from {@code fallback}, so an old or hand-edited
     * file still gives a whole palette.
     *
     * @param prefix put before every key: {@code "nord."} in the file of the built-in palettes, "" in own files
     */
    static Palette fromProperties(String id, Properties properties, String prefix, boolean builtIn,
                                  Palette fallback, String defaultName) {
        EnumMap<PaletteRole, Color> colors = new EnumMap<>(PaletteRole.class);
        Stream.of(PaletteRole.values()).forEach(role -> colors.put(role,
                parseHex(properties.getProperty(prefix + role.key(), "")).orElseGet(() -> Objects.requireNonNull(
                        fallback, () -> "No color for " + role.key() + " in " + id).color(role))));
        String name = properties.getProperty(prefix + NAME, defaultName);
        return new Palette(id, name, builtIn, properties.getProperty(prefix + TEMPLATE), colors);
    }
}
