package at.hsol.fountainizer.plugin.script;

/**
 * The cursor and the selection of a script (spec 8.1), with the version of the text the positions are in.
 *
 * @param from equal to {@code to} without a selection
 */
public record Selection(long version, int cursor, int from, int to) {

    /** Whether text is selected. */
    public boolean isEmpty() {
        return from == to;
    }
}
