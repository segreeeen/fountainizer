package at.felixb.fountainizer.core.api.printer.page;

import at.felixb.fountainizer.core.api.parser.ParserResult;

import java.util.List;

/**
 * Pages a caller adds to a print, such as a page that lists the characters. The printer asks for them each time it
 * prints a script and lays them out as described: the caller says what stands where, the printer measures the texts,
 * wraps them and breaks them onto pages. The caller never needs to know the size of a page.
 */
public interface AddedPages {

    /** Where in the print the pages go. */
    Place place();

    /**
     * The pages for {@code script}, the script that is being printed, in the order they are printed; empty for none.
     * Each one starts on a new page and takes as many pages as it needs.
     */
    List<? extends PageContent> pages(ParserResult script);
}
