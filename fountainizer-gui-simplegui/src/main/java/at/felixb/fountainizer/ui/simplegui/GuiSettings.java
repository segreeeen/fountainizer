package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.Rgb;

import java.util.Map;
import java.util.Set;

/**
 * Everything the user can check in the window; {@link #toOptions()} hands it to the parser and the printers.
 *
 * @param pdf                write a PDF
 * @param html               write an HTML file
 * @param titlePage          print the title page
 * @param characterPage      print the character index
 * @param sort               order of the character index
 * @param takeNumbers        print take numbers next to character lines
 * @param pageNumbers        print page numbers
 * @param highlight          mark the name of {@code highlightCharacter} in light red
 * @param highlightCharacter name of the highlighted character ("" if none)
 */
record GuiSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                   boolean takeNumbers, boolean pageNumbers, boolean highlight, String highlightCharacter) {

    /** The colour behind the name of the marked character: light red. */
    static final Rgb LIGHT_RED = new Colour(0xff, 0xcd, 0xd2);

    /** A colour for the printers. */
    record Colour(int red, int green, int blue) implements Rgb {
    }

    GuiSettings {
        sort = sort == null ? Options.SortMode.BY_NAME : sort;
        highlightCharacter = highlightCharacter == null ? "" : highlightCharacter.trim();
    }

    static GuiSettings defaults() {
        return new GuiSettings(true, false, true, true, Options.SortMode.BY_NAME, true, true, false, "");
    }

    /** At least one output format is checked. */
    boolean hasOutput() {
        return pdf || html;
    }

    /** The options of these settings for parser and printers; a marked character is light red. */
    SimpleOptions toOptions() {
        boolean highlightOn = highlight && !highlightCharacter.isEmpty();
        return new SimpleOptions(titlePage, characterPage, sort,
                takeNumbers ? Set.of(LineType.CHARACTER) : Set.of(), pageNumbers,
                highlightOn ? Map.of(highlightCharacter, LIGHT_RED) : Map.of());
    }
}
