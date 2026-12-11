package at.hsol.fountainizer.core.api.parser.extension;

import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Objects;
import java.util.Optional;

/**
 * What a {@link LineRule} sees of a line and its neighbors (plugin spec, 9.2). Lines that contain only comments are
 * skipped, as if they were not there.
 *
 * @param text             the text of the line, as written, without comments
 * @param previousType     the type of the line before, as the parser found it; empty at the start of the body
 * @param previousText     the text of the line before, as the parser left it; empty if there is none
 * @param nextText         the text of the line after, as written; empty if there is none
 * @param emptyLineBefore  whether the line before is empty, or there is none
 * @param emptyLineAfter   whether the line after is empty, or there is none
 */
public record LineContext(String text, Optional<LineType> previousType, String previousText, String nextText,
                          boolean emptyLineBefore, boolean emptyLineAfter) {

    public LineContext {
        Objects.requireNonNull(text);
        Objects.requireNonNull(previousType);
        Objects.requireNonNull(previousText);
        Objects.requireNonNull(nextText);
    }
}
