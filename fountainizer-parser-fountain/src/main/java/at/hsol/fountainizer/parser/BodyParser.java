package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.LineType;

import java.util.Optional;

public class BodyParser extends Pass<ParserObject> {

    @Override
    public ParserObject apply(ParserObject parserObject) {
        for (int i = 0; i < parserObject.content().getLineCount(); i++) {
            ParserLine l = (ParserLine) parserObject.content().get(i);
            if (l.getLineType() == LineType.COMMENT) {
                continue; // typed in ParserContent#addLine, invisible for classification
            }
            if (l.getText() == null || l.getText().isBlank()) {
                l.setLineType(LineType.EMPTY);
                continue;
            }

            setAttributes(l, parserObject);
        }

        return parserObject;
    }

    private void setAttributes(ParserLine l, ParserObject parserObject) {
        ParserContent content = parserObject.content();
        ParserMetaData stats = parserObject.metaData();

        LineType type = LineClassifier.getType(l, parserObject);
        l.setLineType(type);

        // format text if it conforms to a linetype
        String fText = Formatter.format(l.getText(), type);
        if (fText != null) {
            l.setText(fText);
        }

        // count the linetype and set its number
        stats.considerLine(l);

        // check if character is an abbreviation, if so, replace text (maybe in the future move this as well as character register into ParserContent)
        if (l.getLineType() == LineType.CHARACTER) {
            // "ROBERT = ROB = R" defines abbreviations (registered in considerLine above); only the name is shown.
            l.setText(ParserMetaData.withoutDefinitions(l.getText()));
            String resolved = Optional.ofNullable(stats.resolveCharacterAbbreviation(l.getText())).orElse(l.getText());
            l.setText(resolved);
            l.setLineTypeNumber(stats.getCharacterLines());

            if (ParserConstants.L_DUAL_DIALOGUE.matcher(l.getText()).matches()) {
                l.setDualDialogue(true);
                l.setText(l.getText().replace("^", ""));
                if (l.hasPrev()) {
                    l.getPrev().setDualDialogue(true);
                }
            }
        }


    }
}
