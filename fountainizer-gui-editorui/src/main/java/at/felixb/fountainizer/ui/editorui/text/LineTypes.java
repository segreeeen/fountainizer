package at.felixb.fountainizer.ui.editorui.text;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

/** What the parser made of the lines of a text, by their place in it. */
public final class LineTypes {

    private LineTypes() {
    }

    /**
     * What a line is: its line type, and for a line of a type of a parser extension ({@link LineType#CUSTOM}) the id
     * of that type.
     *
     * @param type         the line type
     * @param customTypeId the id of the type of the parser extension; null for every other line
     */
    public record Kind(LineType type, String customTypeId) {
    }

    /** Line types by line of the text, from 0 ({@link Line#getLineNr()}); lines without a type are left out. */
    public static Map<Integer, LineType> of(Content parsed) {
        return StreamSupport.stream(parsed.spliterator(), false)
                .filter(line -> Objects.nonNull(line.getLineType()))
                .collect(Collectors.toMap(Line::getLineNr, Line::getLineType, (earlier, later) -> later));
    }

    /**
     * What each line of the text is, by line from 0 ({@link Line#getLineNr()}): its type and, for a line of a type of
     * a parser extension, the id of that type; lines without a type are left out.
     */
    public static Map<Integer, Kind> kinds(Content parsed) {
        return StreamSupport.stream(parsed.spliterator(), false)
                .filter(line -> Objects.nonNull(line.getLineType()))
                .collect(Collectors.toMap(Line::getLineNr, LineTypes::kind, (earlier, later) -> later));
    }

    private static Kind kind(Line line) {
        String customTypeId = line.getLineType() == LineType.CUSTOM
                ? line.getCustomType().map(CustomLineType::id).orElse(null) : null;
        return new Kind(line.getLineType(), customTypeId);
    }
}
