package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;


/**
 * @author Felix Batusic
 */
class LineClassifier {

    /** Bold and italic stars anywhere, underline marks around a name (https://fountain.io/syntax#emphasis). */
    private static final Pattern EMPHASIS_MARKS = Pattern.compile("\\*+|^_+|_+$");

    /** The built-in type of {@code l}; {@code session} is asked about transitions and characters. */
    static LineType getType(ParserLine l, Session session) {
        if (l.getText() == null || l.getText().isBlank()) return LineType.EMPTY;
        if (isHeading(l)) return LineType.HEADING;
        if (isLyrics(l)) return LineType.LYRICS;
        if (isCentered(l)) return LineType.CENTERED;
        if (isPagebreak(l)) return LineType.PAGEBREAK;
        if (isTransition(l, session)) return LineType.TRANSITION;
        if (isCharacter(l, session)) return LineType.CHARACTER;
        if (isParenthetical(l)) return LineType.PARENTHETICAL;
        if (isDialogue(l)) return LineType.DIALOGUE;

        return LineType.ACTION;
    }

    /**
     * The type that Fountain's markup at the start of {@code l} gives it, before parser extensions and the dialect are
     * asked: {@code #} a section, {@code =} a synopsis ({@code ===} is a page break), {@code !} action. Empty if the
     * line starts with none of them.
     */
    static Optional<LineType> markedType(ParserLine l) {
        String text = l.getText();
        if (text == null || text.isBlank()) {
            return Optional.empty();
        }
        String start = text.stripLeading();
        if (start.startsWith("#")) {
            return Optional.of(LineType.SECTION);
        }
        if (start.startsWith("=") && !ParserConstants.L_PAGEBREAK.matcher(text).matches()) {
            return Optional.of(LineType.SYNOPSIS);
        }
        if (start.startsWith("!")) {
            return Optional.of(LineType.ACTION);
        }
        return Optional.empty();
    }

    /** How many {@code #} the section {@code text} starts with. */
    static int sectionLevel(String text) {
        Matcher marks = ParserConstants.L_SECTION.matcher(text.stripLeading());
        return marks.find() ? marks.end() : 0;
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

    private static boolean isCharacter(ParserLine l, Session session) {
        if (ParserConstants.L_CHARACTER.matcher(l.getText()).matches()) {
            return true;
        }

        // the extension may be lowercase: "HANS (on the radio)" (https://fountain.io/syntax#character)
        String text = l.getText();
        int parPos = text.indexOf('(');
        String name = parPos > -1 ? text.substring(0, parPos) : text;
        boolean isUpper = !name.isBlank() && name.chars().noneMatch(Character::isLowerCase);

        // a name never ends with a colon: "FADE IN:" or "LATER:" followed by text is action, not a character
        if (EMPHASIS_MARKS.matcher(name.strip()).replaceAll("").strip().endsWith(":")) {
            return false;
        }
        if (session.isCharacter(l)) {
            return true;
        }

        // Fountain: entirely uppercase, an empty line before and no empty line after (dialogue must follow).
        ParserLine next = l.nextSkippingComments();
        boolean textFollows = next != null && !next.emptyText();
        return isUpper && l.hasEmptyLineBefore() && textFollows;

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
                    || session.isTransition(l);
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
