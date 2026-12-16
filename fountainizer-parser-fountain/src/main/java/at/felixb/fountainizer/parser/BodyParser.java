package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.Match;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.regex.Matcher;

public class BodyParser extends Pass<ParserObject> {

    /** The line rules of the extensions; none without. */
    private final LineRules rules;
    /** The session of the dialect, asked while the lines get their types and told about every line. */
    private final Session session;

    /** Parses the body as Fountain is, without extensions. */
    public BodyParser() {
        this(List.of());
    }

    /** Parses the body with the line types of {@code extensions}. */
    public BodyParser(List<ParserExtension> extensions) {
        this(extensions, NoDialect.INSTANCE.start(""));
    }

    /** Parses the body with the line types of {@code extensions}, in the dialect of {@code session}. */
    public BodyParser(List<ParserExtension> extensions, Session session) {
        this.rules = new LineRules(extensions);
        this.session = session;
    }

    @Override
    public ParserObject apply(ParserObject parserObject) {
        parserObject.metaData().bodyStartsAt(parserObject.content().bodyStartLineNr());
        for (int i = 0; i < parserObject.content().getLineCount(); i++) {
            ParserLine l = (ParserLine) parserObject.content().get(i);
            if (l.getLineType() == LineType.COMMENT) {
                continue; // typed in ParserContent#addLine, invisible for classification
            }
            if (l.getText() == null || l.getText().isBlank()) {
                l.setLineType(LineType.EMPTY);
                parserObject.metaData().considerLine(l);
            } else {
                setAttributes(l, parserObject);
            }
            if (l.getLineType() != LineType.CHARACTER) {
                session.lineRead(l, edit(l)); // a character line was passed while its text was as written
            }
        }

        // #13: the last scene ends with the last line
        int count = parserObject.content().getLineCount();
        if (count > 0) {
            parserObject.metaData().endLastScene(parserObject.content().get(count - 1).getLineNr());
        }

        return parserObject;
    }

    /** The one change the session may make on {@code line}: the text, if it is a character line. */
    private static CharacterEdit edit(ParserLine line) {
        return text -> {
            if (line.getLineType() != LineType.CHARACTER) {
                throw new IllegalStateException("Only the text of a character line can be changed, not of "
                        + line.getLineType() + ": '" + line.getText() + "'");
            }
            line.setText(Objects.requireNonNull(text));
        };
    }

    /** Lines after the character that belong to its block: dialogue, parentheticals and lyrics sung there. */
    private static boolean isDialoguePart(LineType type) {
        return type == LineType.DIALOGUE || type == LineType.PARENTHETICAL || type == LineType.LYRICS;
    }

    /**
     * Marks the second character of a dual dialogue and the whole block before it (its dialogue, parentheticals,
     * lyrics and character). The PDF pager places every marked line into the left or right column. Without a preceding
     * character block there is no pair, and nothing is marked.
     */
    private static void markDualPair(ParserLine secondCharacter) {
        ParserLine p = secondCharacter.prevSkippingComments();
        while (p != null && p.getLineType() == LineType.EMPTY) {
            p = p.prevSkippingComments();
        }
        List<ParserLine> firstBlock = new ArrayList<>();
        while (p != null && isDialoguePart(p.getLineType())) {
            firstBlock.add(p);
            p = p.prevSkippingComments();
        }
        if (p == null || p.getLineType() != LineType.CHARACTER) {
            return;
        }
        firstBlock.add(p);
        firstBlock.forEach(line -> line.setDualDialogue(true));
        secondCharacter.setDualDialogue(true);
    }

    private void setAttributes(ParserLine l, ParserObject parserObject) {
        ParserContent content = parserObject.content();
        ParserMetaData stats = parserObject.metaData();

        // the rules of extensions come before the built-in types, or instead of action
        Optional<Match> custom = rules.test(LineRule.Place.BEFORE_BUILTIN, l);
        LineType type = custom.isPresent() ? LineType.CUSTOM : LineClassifier.getType(l, parserObject, session);
        if (type == LineType.ACTION) {
            custom = rules.test(LineRule.Place.INSTEAD_OF_ACTION, l);
            if (custom.isPresent()) {
                type = LineType.CUSTOM;
            }
        }
        l.setLineType(type);
        if (custom.isPresent()) {
            l.setCustomType(custom.get().type());
            l.setTextAsWritten(l.getText()); // to give it back if the line becomes action again
        }
        if (type == LineType.HEADING) {
            l.setHeadingType(LineClassifier.getHeading(l));
        }

        // format text if it conforms to a linetype
        String fText = custom.isPresent()
                ? Formatter.formatCustom(l.getText(), custom.get())
                : Formatter.format(l.getText(), type);
        if (fText != null) {
            l.setText(fText);
        }
        if (type == LineType.HEADING) {
            // "INT. HOUSE - DAY #12A#": the number belongs to the scene, the heading is printed without it
            Matcher number = ParserConstants.L_SCENE_NUMBER.matcher(l.getText());
            if (number.find()) {
                l.setSceneNumber(number.group(1));
                l.setText(l.getText().substring(0, number.start()));
            }
        }

        // count the linetype and set its number
        stats.considerLine(l);

        if (l.getLineType() == LineType.CHARACTER) {
            // "BOB ^": second half of a dual dialogue, also with definitions: "ROBERT = ROB ^"
            boolean dual = ParserConstants.L_DUAL_DIALOGUE.matcher(l.getText()).matches();
            if (dual) {
                l.setText(l.getText().replace("^", "").trim());
                markDualPair(l);
            }

            // the session sees the names as written, with their definitions: "ROBERT = ROB = R", "ROB (V.O.)"
            session.lineRead(l, edit(l));

            // "ROBERT = ROB = R" defines abbreviations (registered in considerLine above); only the name is shown.
            l.setText(ParserMetaData.withoutDefinitions(l.getText()));
            // names as written (with extension), abbreviations replaced by the full name
            l.setText(stats.displayText(l.getText()));
            l.setLineTypeNumber(stats.getCharacterLines());
        } else if (isDialoguePart(l.getLineType())) {
            // dialogue, parentheticals and lyrics belong to the dual block of their character.
            // Standalone lyrics are never marked: their previous line is empty or action, never dual.
            ParserLine prev = l.prevSkippingComments();
            if (prev != null && prev.isDualDialogue()
                    && (prev.getLineType() == LineType.CHARACTER || isDialoguePart(prev.getLineType()))) {
                l.setDualDialogue(true);
            }
        }


    }
}
