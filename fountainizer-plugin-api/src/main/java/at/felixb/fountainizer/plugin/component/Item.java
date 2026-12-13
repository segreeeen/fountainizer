package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.ui.Icon;

import java.util.Objects;
import java.util.Optional;
import java.util.OptionalInt;

/**
 * An entry of an {@link ItemList}: a text, and if wanted a second line, a symbol and a color. A click on
 * it goes to a line of the script ({@link #withLine}) or calls code of the plugin ({@link #withOnSelect}).
 *
 * <pre>{@code
 * Item.of(sound.text()).withDetail(sound.scene()).withLine(sound.line())
 * }</pre>
 */
public final class Item {

    private final String text;
    private final String detail;
    private final Icon icon;
    private final Color color;
    private final int line;
    private final Runnable onSelect;

    private Item(String text, String detail, Icon icon, Color color, int line, Runnable onSelect) {
        this.text = Objects.requireNonNull(text);
        this.detail = detail;
        this.icon = icon;
        this.color = color;
        this.line = line;
        this.onSelect = onSelect;
    }

    /** An entry that shows {@code text} and does nothing when clicked. */
    public static Item of(String text) {
        return new Item(text, null, null, null, -1, null);
    }

    /** The same, with {@code detail} as a second, paler line. */
    public Item withDetail(String detail) {
        return new Item(text, Objects.requireNonNull(detail), icon, color, line, onSelect);
    }

    /** The same, with {@code icon} in front of the text. */
    public Item withIcon(Icon icon) {
        return new Item(text, detail, Objects.requireNonNull(icon), color, line, onSelect);
    }

    /** The same, with a dot in {@code color} in front of the text, such as the color of a person. */
    public Item withColor(Color color) {
        return new Item(text, detail, icon, Objects.requireNonNull(color), line, onSelect);
    }

    /**
     * The same, going to {@code line} of the script in front when clicked: lines count from 0, as in the parser
     * result. Instead of {@link #withOnSelect}.
     *
     * @throws IllegalArgumentException if {@code line} is below 0
     */
    public Item withLine(int line) {
        if (line < 0) {
            throw new IllegalArgumentException("Lines count from 0, not " + line);
        }
        return new Item(text, detail, icon, color, line, null);
    }

    /** The same, calling {@code onSelect} on the plugin's thread when clicked. Instead of {@link #withLine}. */
    public Item withOnSelect(Runnable onSelect) {
        return new Item(text, detail, icon, color, -1, Objects.requireNonNull(onSelect));
    }

    /** The first line. */
    public String text() {
        return text;
    }

    /** The second, paler line, if it has one. */
    public Optional<String> detail() {
        return Optional.ofNullable(detail);
    }

    /** The symbol in front of the text, if it has one. */
    public Optional<Icon> icon() {
        return Optional.ofNullable(icon);
    }

    /** The color of the dot in front of the text, if it has one. */
    public Optional<Color> color() {
        return Optional.ofNullable(color);
    }

    /** The line it goes to; empty if it calls {@link #onSelect()} or nothing. */
    public OptionalInt line() {
        return line < 0 ? OptionalInt.empty() : OptionalInt.of(line);
    }

    /** What it calls when clicked; empty if it goes to a line or does nothing. */
    public Optional<Runnable> onSelect() {
        return Optional.ofNullable(onSelect);
    }
}
