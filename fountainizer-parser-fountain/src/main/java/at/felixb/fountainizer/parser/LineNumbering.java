package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.Collections;
import java.util.EnumSet;
import java.util.IdentityHashMap;
import java.util.Objects;
import java.util.Set;

/** The numbers a session of a dialect may set: only on lines of this result, only on the kinds that are numbered. */
final class LineNumbering implements Numbering {

    /** The kinds of lines that have a number printed beside them. */
    private static final Set<LineType> NUMBERED = EnumSet.of(LineType.HEADING, LineType.CHARACTER, LineType.ACTION,
            LineType.TRANSITION, LineType.CENTERED, LineType.LYRICS);

    private final Set<Line> lines = Collections.newSetFromMap(new IdentityHashMap<>());

    LineNumbering(ParserContent content) {
        for (int i = 0; i < content.getLineCount(); i++) {
            lines.add(content.get(i));
        }
    }

    @Override
    public void setTakeNumber(Line line, int take) {
        ParserLine own = own(line);
        if (own.getLineType() != LineType.CHARACTER) {
            throw new IllegalArgumentException("Only a character line has a take number, not one of "
                    + own.getLineType() + ": '" + own.getText() + "'");
        }
        own.setLineTypeNumber(take);
    }

    @Override
    public void setNumber(Line line, String number) {
        ParserLine own = own(line);
        Objects.requireNonNull(number);
        if (!NUMBERED.contains(own.getLineType())) {
            throw new IllegalArgumentException("A line of " + own.getLineType() + " has no number: '"
                    + own.getText() + "'");
        }
        own.setNumber(number);
    }

    /** {@code line} as a line of this result. */
    private ParserLine own(Line line) {
        Objects.requireNonNull(line);
        if (!lines.contains(line)) {
            throw new IllegalArgumentException("The line is not one of this result: '" + line.getText() + "'");
        }
        return (ParserLine) line;
    }
}
