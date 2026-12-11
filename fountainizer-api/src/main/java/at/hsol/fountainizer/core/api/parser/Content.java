package at.hsol.fountainizer.core.api.parser;

import at.hsol.fountainizer.core.api.types.LineType;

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

    Map<LineType, List<Line>> getTitlepageLines();

    /**
     * The lines of the keys of the title page that extensions add (plugin spec, 13.3), by the key as the extension
     * has it, in the order of the script; those that are printed are also in {@link #getTitlepageLines()}. Empty
     * without extensions.
     */
    default Map<String, List<Line>> getCustomTitlePageFields() {
        return Map.of();
    }

}
