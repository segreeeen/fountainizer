package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.HeadingType;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;


/**
 * @author Felix Batusic
 */
class LineClassifier {

    static LineType getType(ParserLine l, ParserObject parserObject) {
        if (l.getText() == null || l.getText().isBlank()) return LineType.EMPTY;
        if (isHeading(l)) return LineType.HEADING;
        if (isLyrics(l)) return LineType.LYRICS;
        if (isCentered(l)) return LineType.CENTERED;
        if (isPagebreak(l)) return LineType.PAGEBREAK;
        if (isTransition(l)) return LineType.TRANSITION;
        if (isCharacter(l, parserObject.metaData())) return LineType.CHARACTER;
        if (isParenthetical(l)) return LineType.PARENTHETICAL;
        if (isDialogue(l)) return LineType.DIALOGUE;

        return LineType.ACTION;
    }

    private static boolean isHeading(ParserLine l) {
        if (l.getPrev() != null) {
            if (l.getText() != null && l.getPrev().emptyText()) {
                return l.getText().matches(ParserConstants.L_HEADING);
            }
        }
        return false;
    }

    private static HeadingType getHeading(ParserLine l) {
        String text = l.getText();
        if (text.matches(ParserConstants.L_HEADING_INT)) {
            return HeadingType.INT;
        } else if (text.matches(ParserConstants.L_HEADING_EXT)) {
            return HeadingType.EXT;
        } else if (text.matches(ParserConstants.L_HEADING_EST)) {
            return HeadingType.EST;
        } else if (text.matches(ParserConstants.L_HEADING_INT_EXT)) {
            return HeadingType.INT_EXT;
        } else if (text.matches(ParserConstants.L_HEADING_CUSTOM)) {
            return HeadingType.CUSTOM;
        } else {
            return null;
        }
    }

    private static boolean isCharacter(ParserLine l, ParserMetaData stats) {
        if (stats.resolveCharacterAbbreviation(l.getText()) != null) {
            return true;
        }

        if (l.getText().matches(ParserConstants.L_CHARACTER)) {
            return true;
        }

        boolean isUpper = l.getText().chars().noneMatch(Character::isLowerCase);

        return isUpper && l.hasEmptyLineBefore();

    }

    private static boolean isDialogue(ParserLine l) {
        if (l.hasPrev()) {
            Line prevLine = l.getPrev();
            return prevLine.getLineType() == LineType.CHARACTER
                    || prevLine.getLineType() == LineType.PARENTHETICAL
                    || prevLine.getLineType() == LineType.DIALOGUE;
        }

        return false;
    }

    private static boolean isParenthetical(ParserLine l) {
        return l.getText().matches(ParserConstants.L_PARENTHETICAL);

    }

    private static boolean isTransition(ParserLine l) {
        if (l.hasEmptyLineBefore() && l.hasEmptyLineAfter()) {
            return l.getText().matches(ParserConstants.L_TRANSITION_2) || l.getText().matches(ParserConstants.L_TRANSITION_1);
        }
        return false;
    }

    private static boolean isLyrics(ParserLine l) {
        return l.getText().startsWith(ParserConstants.L_LYRICS);
    }

    private static boolean isCentered(ParserLine l) {
        return l.getText().matches(ParserConstants.L_CENTERED);
    }

    private static boolean isPagebreak(ParserLine l) {
        return l.getText().matches(ParserConstants.L_PAGEBREAK);
    }

}
