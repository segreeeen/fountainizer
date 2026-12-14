package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.types.Rgb;

import java.util.Collection;
import java.util.List;

/**
 * The colours characters are marked with in print: light ones, as of highlighters, so that black letters stay easy to
 * read on them, also printed in black and white.
 */
public final class MarkColours {

    /** Yellow, green, blue, pink, orange, violet, turquoise, light grey: in the order characters get them. */
    public static final List<Rgb> PALETTE = List.of(Rgb.of("#fff59d"), Rgb.of("#c5e1a5"), Rgb.of("#b3e5fc"),
            Rgb.of("#f8bbd0"), Rgb.of("#ffcc80"), Rgb.of("#d1c4e9"), Rgb.of("#b2dfdb"), Rgb.of("#e0e0e0"));

    private MarkColours() {
    }

    /**
     * The colour for the next character marked: the first of the palette no character in {@code used} has; if all
     * are used, the palette begins again, by how many are used.
     */
    public static Rgb next(Collection<Rgb> used) {
        return PALETTE.stream().filter(colour -> !used.contains(colour)).findFirst()
                .orElse(PALETTE.get(used.size() % PALETTE.size()));
    }
}
