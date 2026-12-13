package at.felixb.fountainizer.ui.editorui.editor;

import java.util.Locale;
import java.util.Objects;

/**
 * How a mark in the text looks: a kind and a color of CSS, either a color of the palette by its looked-up name, such
 * as {@code -fe-accent}, or a fixed one such as {@code #3a7bd5}.
 */
public record TextMarkStyle(Kind kind, String color) {

    public enum Kind {
        WAVY,
        UNDERLINE,
        BACKGROUND
    }

    /** The beginning of the style classes of background marks. */
    static final String BACKGROUND_CLASS = "text-mark-background-";

    /**
     * @throws IllegalArgumentException if {@code color} is neither a looked-up color nor {@code #} and six hex digits
     */
    public TextMarkStyle {
        Objects.requireNonNull(kind);
        if (!color.matches("-fe-[a-z-]+|#[0-9a-fA-F]{6}")) {
            throw new IllegalArgumentException("Not a color for a mark: " + color);
        }
    }

    /** The style class of the text under such a mark, such as {@code text-mark-wavy-accent}. */
    public String styleClass() {
        String name = color.startsWith("#") ? color.substring(1).toLowerCase(Locale.ROOT) : color.substring(4);
        return "text-mark-" + kind.name().toLowerCase(Locale.ROOT) + "-" + name;
    }
}
