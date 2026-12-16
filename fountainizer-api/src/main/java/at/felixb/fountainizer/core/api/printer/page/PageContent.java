package at.felixb.fountainizer.core.api.printer.page;

import java.util.List;

/**
 * What an added page prints, from top to bottom: its blocks, laid out in its columns. The printer starts it on a new
 * page and breaks it onto as many pages as it needs, without header, footer or page number.
 */
public interface PageContent {

    /** The columns of the page, from left to right; there is at least one. */
    List<? extends Column> columns();

    /** The blocks of the page, from top to bottom. */
    List<? extends Block> blocks();
}
