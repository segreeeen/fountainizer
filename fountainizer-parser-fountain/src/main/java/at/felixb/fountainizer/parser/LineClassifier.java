package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;


/**
 * @author Felix Batusic
 */
class LineClassifier {

    /** The built-in type of {@code l}; {@code session} is asked about transitions and characters. */
    static LineType getType(ParserLine l, ParserObject parserObject, Session session) {
        if (l.getText() == null || l.getText().isBlank()) return LineType.EMPTY;
        if (isHeading(l)) return LineType.HEADING;
        if (isLyrics(l)) return LineType.LYRICS;
        if (isCentered(l)) return LineType.CENTERED;
        if (isPagebreak(l)) return LineType.PAGEBREAK;
        if (isTransition(l, session)) return LineType.TRANSITION;
        if (isCharacter(l, parserObject.metaData(), session)) return LineType.CHARACTER;
        if (isParenthetical(l)) return LineType.PARENTHETICAL;
        if (isDialogue(l)) return LineType.DIALOGUE;

        return LineType.ACTION;
    }

    private static boolean isHeading(ParserLine l) {
        return l.getText() != null && l.hasEmptyLineBefore()
                && ParserConstants.L_HEADING.matcher(l.getText()).matches();
    }

    /** Type of a heading line, from its unformatted text. INT/EXT is checked first: "INT./EXT." also matches INT. */
    static HeadingType getHeading(ParserLine l) {
        String text = l.getText();
        if (ParserConstants.L_HEADING_INT_EXT.matcher(text).matches()) {
            return HeadingType.INT_EXT;
        } else if (ParserConstants.L_HEADING_INT.matcher(text).matches()) {
            return HeadingType.INT;
        } else if (ParserConstants.L_HEADING_EXT.matcher(text).matches()) {
            return HeadingType.EXT;
        } else if (ParserConstants.L_HEADING_EST.matcher(text).matches()) {
            return HeadingType.EST;
        } else if (ParserConstants.L_HEADING_CUSTOM.matcher(text).matches()) {
            return HeadingType.CUSTOM;
        } else {
            return null;
        }
    }

    private static boolean isCharacter(ParserLine l, ParserMetaData stats, Session session) {
        if (ParserConstants.L_CHARACTER.matcher(l.getText()).matches()) {
            return true;
        }

        // the extension may be lowercase: "HANS (on the radio)" (https://fountain.io/syntax#character)
        String text = l.getText();
        int parPos = text.indexOf('(');
        String name = parPos > -1 ? text.substring(0, parPos) : text;
        boolean isUpper = !name.isBlank() && name.chars().noneMatch(Character::isLowerCase);

        // a name never ends with a colon: "FADE IN:" or "LATER:" followed by text is action, not a character
        if (ParserMetaData.withoutEmphasis(name).endsWith(":")) {
            return false;
        }

        // a known name or abbreviation, but only in uppercase: "Will (6) sits on the floor." is action. Not right
        // after a character or its parenthetical, where dialogue must come: in "FELIX" over "FELIX" he says his name.
        if (isUpper && stats.resolveCharacterAbbreviation(text) != null && !awaitsDialogue(l.prevSkippingComments())) {
            return true;
        }
        if (session.isCharacter(l)) {
            return true;
        }

        // Fountain: entirely uppercase, an empty line before and no empty line after (dialogue must follow).
        ParserLine next = l.nextSkippingComments();
        boolean textFollows = next != null && !next.emptyText();
        return isUpper && l.hasEmptyLineBefore() && textFollows;

    }

    /** Whether the line after {@code prev} must be dialogue: {@code prev} is a character or a parenthetical. */
    private static boolean awaitsDialogue(ParserLine prev) {
        return prev != null
                && (prev.getLineType() == LineType.CHARACTER || prev.getLineType() == LineType.PARENTHETICAL);
    }

    private static boolean isDialogue(ParserLine l) {
        return continuesDialogueBlock(l.prevSkippingComments());
    }

    /**
     * True if a line directly after {@code prev} still belongs to a dialogue block: {@code prev} is the character,
     * dialogue or a parenthetical, or lyrics sung inside such a block (~ lines between character and dialogue).
     */
    static boolean continuesDialogueBlock(ParserLine prev) {
        while (prev != null && prev.getLineType() == LineType.LYRICS) {
            prev = prev.prevSkippingComments();
        }
        if (prev == null) {
            return false;
        }
        LineType t = prev.getLineType();
        return t == LineType.CHARACTER || t == LineType.PARENTHETICAL || t == LineType.DIALOGUE;
    }

    private static boolean isParenthetical(ParserLine l) {
        return ParserConstants.L_PARENTHETICAL.matcher(l.getText()).matches();

    }

    /** A transition as the parser knows it, or as {@code session} says where the parser says no. */
    private static boolean isTransition(ParserLine l, Session session) {
        if (l.hasEmptyLineBefore() && l.hasEmptyLineAfter()) {
            return ParserConstants.L_TRANSITION_2.matcher(l.getText()).matches() || ParserConstants.L_TRANSITION_1.matcher(l.getText()).matches()
                    || ParserConstants.L_TRANSITION_DE.matcher(l.getText()).matches() || session.isTransition(l);
        }
        return false;
    }

    private static boolean isLyrics(ParserLine l) {
        return ParserConstants.L_LYRICS.matcher(l.getText()).matches();
    }

    private static boolean isCentered(ParserLine l) {
        return ParserConstants.L_CENTERED.matcher(l.getText()).matches();
    }

    private static boolean isPagebreak(ParserLine l) {
        return ParserConstants.L_PAGEBREAK.matcher(l.getText()).matches();
    }

}
