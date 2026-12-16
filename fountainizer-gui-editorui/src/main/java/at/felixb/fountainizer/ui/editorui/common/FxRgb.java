package at.felixb.fountainizer.ui.editorui.common;

import at.felixb.fountainizer.core.api.types.Rgb;

import javafx.scene.paint.Color;

/** Colours of the printers ({@link Rgb}) as colours of JavaFX, and back. */
public final class FxRgb {

    private FxRgb() {
    }

    public static Color toFx(Rgb rgb) {
        return Color.rgb(rgb.red(), rgb.green(), rgb.blue());
    }

    /** The colour without its opacity. */
    public static Colour of(Color color) {
        return new Colour((int) Math.round(color.getRed() * 255), (int) Math.round(color.getGreen() * 255),
                (int) Math.round(color.getBlue() * 255));
    }
}
