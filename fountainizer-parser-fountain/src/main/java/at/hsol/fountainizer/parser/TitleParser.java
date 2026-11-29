package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.LinkedList;
import java.util.List;

public class TitleParser extends Pass<ParserObject> {

    @Override
    public ParserObject apply(ParserObject parserObject) {
        //check if there is a title as first line in script
        if (getTitleType(parserObject.content().get(0)) == null) {
            return parserObject;
        }

        List<ParserLine> titleParserLines = new LinkedList<>();
        ParserLine line = (ParserLine) parserObject.content().get(0);
        boolean findTitleLines = true;
        while (line.hasNext() && findTitleLines) {
            if (line.getNext().emptyText()) {
                findTitleLines = false;
                continue;
            }

            LineType t = getTitleType(line);
            line.setType(t);
            line.setText(Formatter.format(line.getText(), t));

            parserObject.content().addTitlePageLine(t, line);
        }

        return parserObject;
    }

    private LineType getTitleType(Line l) {
        if (!l.emptyText()) {
            if (l.getText().matches(ParserConstants.TP_CENTERED)) {
                return LineType.TITLEPAGE_CENTERED;
            } else if (l.getText().matches(ParserConstants.TP_LEFT)) {
                return LineType.TITLEPAGE_LEFT;
            } else if (l.getText().matches(ParserConstants.TP_TITLE)) {
                return LineType.TITLEPAGE_TITLE;
            } else {
                return null;
            }
        }
        return null;
    }
}
