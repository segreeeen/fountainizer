package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.printer.html.HtmlOptions;
import at.felixb.fountainizer.printer.pdf.PdfOptions;

/**
 * Everything the user can check in the window. The PDF options are passed to the parser and the PDF printer; the
 * HTML printer does not use them (yet).
 *
 * @param pdf                write a PDF
 * @param html               write an HTML file
 * @param titlePage          print the title page
 * @param characterPage      print the character index
 * @param sort               order of the character index
 * @param takeNumbers        print take numbers next to character lines
 * @param pageNumbers        print page numbers
 * @param highlight          print the lines of {@code highlightCharacter} in red
 * @param highlightCharacter name of the highlighted character ("" if none)
 */
record GuiSettings(boolean pdf, boolean html, boolean titlePage, boolean characterPage, Options.SortMode sort,
                   boolean takeNumbers, boolean pageNumbers, boolean highlight, String highlightCharacter) {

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

    PdfOptions toPdfOptions() {
        return applyTo(new PdfOptions());
    }

    HtmlOptions toHtmlOptions() {
        return applyTo(new HtmlOptions(false));
    }

    private <T extends Options> T applyTo(T o) {
        o.setPrintTitlePage(titlePage);
        o.setPrintCharacterPage(characterPage);
        o.setSortCharacters(sort);
        o.setPrintTakeNumbers(takeNumbers);
        o.setPrintPageNumbers(pageNumbers);
        boolean highlightOn = highlight && !highlightCharacter.isEmpty();
        o.setCustomCharacterScript(highlightOn);
        o.setCustomCharacter(highlightOn ? highlightCharacter : null);
        return o;
    }
}
