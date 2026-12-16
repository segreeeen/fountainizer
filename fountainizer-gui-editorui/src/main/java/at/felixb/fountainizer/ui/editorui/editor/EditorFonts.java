package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.printer.pdf.PdfPrinterFactory;
import javafx.scene.text.Font;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Loads Courier Prime, the font of printed scripts, so the editor looks the same on every system.
 * <p>
 * The font files belong to fountainizer-printer-pdf, in its folder courier-prime; that name is no package name, so
 * other modules may read the files. After {@link #load()},
 * CSS can use {@code -fx-font-family: "Courier Prime"} with bold and italic.
 */
public final class EditorFonts {

    private static final System.Logger LOG = System.getLogger(EditorFonts.class.getName());

    private static final String FONT_FOLDER = "courier-prime/";
    private static final List<String> FONT_FILES = List.of(
            "CourierPrime.ttf", "CourierPrimeBold.ttf", "CourierPrimeItalic.ttf", "CourierPrimeBoldItalic.ttf");

    /** The size only matters for the returned Font object; CSS sets its own size. */
    private static final double ANY_SIZE = 12;

    private EditorFonts() {
    }

    /** Registers the fonts with JavaFX. Without them the editor falls back to the default font of the system. */
    public static void load() {
        FONT_FILES.forEach(EditorFonts::load);
    }

    private static void load(String file) {
        try (InputStream in = PdfPrinterFactory.class.getModule().getResourceAsStream(FONT_FOLDER + file)) {
            if (in == null || Font.loadFont(in, ANY_SIZE) == null) {
                LOG.log(System.Logger.Level.WARNING, "Font {0} could not be loaded", file);
            }
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "Font " + file + " could not be loaded", e);
        }
    }
}
