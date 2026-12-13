package at.felixb.fountainizer.ui.editorui.extension;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

/** Puts the blocks of a {@link Register} one after the other, as a menu or a toolbar shows them. */
public final class Blocks {

    private Blocks() {
    }

    /**
     * The entries of all blocks with a line between two blocks. Lines at the start, at the end and right after
     * another line are left out, also those that were added as entries.
     *
     * @param line   the entry that stands for a line
     * @param isLine whether an entry is a line
     */
    public static <T> List<T> joinWithLines(List<List<T>> blocks, T line, Predicate<T> isLine) {
        List<T> joined = new ArrayList<>();
        for (List<T> block : blocks) {
            addLine(joined, line, isLine);
            for (T entry : block) {
                if (isLine.test(entry)) {
                    addLine(joined, line, isLine);
                } else {
                    joined.add(entry);
                }
            }
        }
        while (!joined.isEmpty() && isLine.test(joined.getLast())) {
            joined.removeLast();
        }
        return List.copyOf(joined);
    }

    /** A line after the entries so far; none at the start and none right after another line. */
    private static <T> void addLine(List<T> entries, T line, Predicate<T> isLine) {
        if (!entries.isEmpty() && !isLine.test(entries.getLast())) {
            entries.add(line);
        }
    }
}
