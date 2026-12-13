package at.felixb.fountainizer.printer.pdf;

/**
 * The font of the printed script, for programs that show a script like it is printed (the editor indents its lines
 * in characters of its own font). Paper, margins and spacing are those of {@code Options.pageLayout()}. Values in
 * points (1/72 inch) of the printed page.
 */
public final class PdfLayout {

    /** Size of the script's font, Courier Prime. */
    public static final float FONT_SIZE = 12;
    /** Width of one character: Courier Prime is monospaced, every glyph 600 of 1000 units wide. */
    public static final float CHARACTER_WIDTH = FONT_SIZE * 600 / 1000;

    private PdfLayout() {
    }
}
