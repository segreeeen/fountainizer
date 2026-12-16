package at.felixb.fountainizer.core.api.printer.page;

import java.util.List;

/**
 * A line of an added page: its cells side by side. If a text of a cell is wrapped, the row is as high as its
 * longest cell.
 */
public interface Row {

    /** The cells of the row; two cells must not share a column. */
    List<? extends Cell> cells();
}
