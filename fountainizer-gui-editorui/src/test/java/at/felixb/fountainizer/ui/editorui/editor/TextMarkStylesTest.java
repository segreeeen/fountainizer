package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.theme.Palette;
import at.felixb.fountainizer.ui.editorui.theme.PaletteRole;
import at.felixb.fountainizer.ui.editorui.theme.Palettes;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The style classes and the stylesheet of the marks in the text. */
class TextMarkStylesTest {

    @Test
    void theClassNamesTheKindAndTheColor() {
        assertEquals("text-mark-wavy-transition",
                new TextMarkStyle(TextMarkStyle.Kind.WAVY, "-fe-transition").styleClass());
        assertEquals("text-mark-background-3a7bd5",
                new TextMarkStyle(TextMarkStyle.Kind.BACKGROUND, "#3A7BD5").styleClass());
        assertThrows(IllegalArgumentException.class, () -> new TextMarkStyle(TextMarkStyle.Kind.WAVY, "red; x: y"));
    }

    @Test
    void linesTakeTheColorAsItIsAndABackgroundIsSeeThrough() {
        Palette palette = Palettes.builtIn().getFirst();
        String css = TextMarkStyles.css(List.of(new TextMarkStyle(TextMarkStyle.Kind.WAVY, "-fe-transition"),
                new TextMarkStyle(TextMarkStyle.Kind.UNDERLINE, "#3a7bd5"),
                new TextMarkStyle(TextMarkStyle.Kind.BACKGROUND, "-fe-accent")), palette);
        javafx.scene.paint.Color accent = palette.color(PaletteRole.ACCENT);
        String seeThrough = String.format(Locale.ROOT, "rgba(%d, %d, %d, 0.35)", Math.round(accent.getRed() * 255),
                Math.round(accent.getGreen() * 255), Math.round(accent.getBlue() * 255));
        assertEquals(".text-mark-background-accent { -rtfx-background-color: " + seeThrough + "; }\n"
                + ".text-mark-underline-3a7bd5 { -rtfx-underline-color: #3a7bd5; -rtfx-underline-width: 1.5;"
                + " -rtfx-underline-wave-radius: 0; }\n"
                + ".text-mark-wavy-transition { -rtfx-underline-color: -fe-transition; -rtfx-underline-width: 1;"
                + " -rtfx-underline-wave-radius: 1.5; }\n", css);
        assertTrue(TextMarkStyles.css(List.of(), palette).isEmpty());
    }
}
