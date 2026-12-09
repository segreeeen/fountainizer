package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/** What the parser made of the lines of a text, by their place in it. */
public final class LineTypes {

    private LineTypes() {
    }

    /** Line types by line of the text, from 0 ({@link Line#getLineNr()}); lines without a type are left out. */
    public static Map<Integer, LineType> of(Content parsed) {
        return StreamSupport.stream(parsed.spliterator(), false)
                .filter(line -> Objects.nonNull(line.getLineType()))
                .collect(Collectors.toMap(Line::getLineNr, Line::getLineType, (earlier, later) -> later));
    }
}
