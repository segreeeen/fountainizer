package at.felixb.fountainizer.core.api.printer.page;

/**
 * A column of an added page. Two columns next to each other are two characters apart. A column that fits its texts
 * is as wide as the widest text in it, counting only the cells that lie in this column alone; the columns that fill
 * share what is left of the line equally.
 */
public interface Column {

    /** How wide the column is. */
    Width width();
}
