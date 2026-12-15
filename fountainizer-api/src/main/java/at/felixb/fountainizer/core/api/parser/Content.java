package at.felixb.fountainizer.core.api.parser;

import at.felixb.fountainizer.core.api.types.LineType;

import java.util.List;
import java.util.Map;
import java.util.Optional;

public interface Content extends Iterable<Line> {
    Line get(int paramInt);

    Line getFirst();

    Optional<Line> getNext(Line paramLine);

    Optional<Line> getPrev(Line paramLine);

    /** @deprecated use {@link Line#hasNext()}. */
    @Deprecated
    default boolean hasNext(Line paramLine) {
        return paramLine.hasNext();
    }

    int getLineCount();

    /** @deprecated use {@code !l.hasPrev() || l.getPrev().emptyText()}. */
    @Deprecated
    default boolean prevLineIsEmpty(Line paramLine) {
        return !paramLine.hasPrev() || paramLine.getPrev().emptyText();
    }

    /** @deprecated use {@code !l.hasNext() || l.getNext().emptyText()}. */
    @Deprecated
    default boolean nextLineIsEmpty(Line paramLine) {
        return !paramLine.hasNext() || paramLine.getNext().emptyText();
    }

    /**
     * The printed lines of the title page, by where they are printed. Within a place they come in the order they
     * are printed: by their key, in an order that does not depend on the script (in the middle the credit, the
     * author and the source; at the bottom left contact, notes and copyright; keys of extensions after the
     * built-in ones), and keys of the same rank in the order of the script. The lines of one key stay together and
     * share their line type number.
     */
    Map<LineType, List<Line>> getTitlepageLines();

    /**
     * The lines of the keys of the title page that extensions add, by the key as the extension
     * has it, in the order of the script; those that are printed are also in {@link #getTitlepageLines()}. Empty
     * without extensions.
     */
    default Map<String, List<Line>> getCustomTitlePageFields() {
        return Map.of();
    }

    /**
     * The lines of every key of the title page with a value, printed or not ({@code revision} is not printed), by the
     * key in small letters with single spaces ({@code "draft date"}), in the order of the script. The lines of a
     * value over several lines are together under its key. Empty if the script has no title page.
     */
    default Map<String, List<Line>> getTitlePageFields() {
        return Map.of();
    }

}
