package at.felixb.fountainizer.core.api.printer.page;

import java.util.List;

/**
 * Rows that belong together. The printer keeps a block on one page: if it does not fit on the rest of a page, it
 * starts on the next one. Only a block longer than a whole page is broken, between two printed lines.
 */
public interface Block {

    /** How many empty lines stand before the block; they are left out where the block starts a page. */
    int spaceBefore();

    /** The rows of the block, from top to bottom. */
    List<? extends Row> rows();
}
