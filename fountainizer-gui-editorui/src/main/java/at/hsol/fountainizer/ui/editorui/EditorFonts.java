package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.printer.pdf.PdfPrinterFactory;
import javafx.scene.text.Font;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

/**
 * Loads Courier Prime, the font of printed scripts, so the editor looks the same on every system.
 * <p>
 * The font files belong to fountainizer-printer-pdf, which opens its fonts package for this. After {@link #load()},
 * CSS can use {@code -fx-font-family: "Courier Prime"} with bold and italic.
 */
final class EditorFonts {

    private static final System.Logger LOG = System.getLogger(EditorFonts.class.getName());

    private static final String FONT_FOLDER = "at/hsol/fountainizer/printer/pdf/fonts/";
    private static final List<String> FONT_FILES = List.of(
            "CourierPrime.ttf", "CourierPrimeBold.ttf", "CourierPrimeItalic.ttf", "CourierPrimeBoldItalic.ttf");

    /** The size only matters for the returned Font object; CSS sets its own size. */
    private static final double ANY_SIZE = 12;

    private EditorFonts() {
    }

    /** Registers the fonts with JavaFX. Without them the editor falls back to the default font of the system. */
    static void load() {
        Module printerModule = PdfPrinterFactory.class.getModule();
        for (String file : FONT_FILES) {
            try (InputStream in = printerModule.getResourceAsStream(FONT_FOLDER + file)) {
                if (in == null || Font.loadFont(in, ANY_SIZE) == null) {
                    LOG.log(System.Logger.Level.WARNING, "Font {0} could not be loaded", file);
                }
            } catch (IOException e) {
                LOG.log(System.Logger.Level.WARNING, "Font " + file + " could not be loaded", e);
            }
        }
    }
}
