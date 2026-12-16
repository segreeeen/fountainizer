package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit;
import at.felixb.fountainizer.core.api.parser.dialect.Numbering;
import at.felixb.fountainizer.core.api.parser.dialect.Session;
import at.felixb.fountainizer.core.api.parser.dialect.TitlePlace;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.block.FountainizerBlock;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * One parse in the Fountainizer dialect. What it adds to Fountain:
 * <ul>
 *     <li>a name a character line already gave, or one of its abbreviations, in capitals makes a line a character,
 *     but not right after a character or its parenthetical, where dialogue must come;</li>
 *     <li>German transitions: a line in capitals that ends with {@code ZU:} or {@code AUF:};</li>
 *     <li>abbreviations: {@code ROBERT = ROB = R} defines ROB and R, and a line {@code ROB} is printed as ROBERT;</li>
 *     <li>the characters with their takes and what the block at the end of the script notes about them, in the
 *     order the script's options give;</li>
 *     <li>the numbers of scenes, paragraphs and takes;</li>
 *     <li>where the entries of the title page are printed: the title on top, credit, author and source in the
 *     middle, the draft date at the bottom right, contact, notes and copyright at the bottom left; the options
 *     older versions wrote there are not printed.</li>
 * </ul>
 */
final class FountainizerSession implements Session {

    private static final Pattern GERMAN_TRANSITION = Pattern.compile("[^\\p{Ll}]*\\s(ZU|AUF):");

    /**
     * Where the entries of the keys of the title page are printed, and their order within the place. The options
     * that older versions wrote on the title page ({@code Fountainizer: …}) belong to it, but are not printed.
     */
    private static final Map<String, TitlePlace> TITLE_PLACES = Map.of(
            "fountainizer", new Place(LineType.TITLEPAGE, 0),
            "title", new Place(LineType.TITLEPAGE_TITLE, 0),
            "credit", new Place(LineType.TITLEPAGE_CENTERED, 0),
            "author", new Place(LineType.TITLEPAGE_CENTERED, 1),
            "source", new Place(LineType.TITLEPAGE_CENTERED, 2),
            "draft date", new Place(LineType.TITLEPAGE_RIGHT, 0),
            "contact", new Place(LineType.TITLEPAGE_LEFT, 0),
            "notes", new Place(LineType.TITLEPAGE_LEFT, 1),
            "copyright", new Place(LineType.TITLEPAGE_LEFT, 2));

    private record Place(LineType place, int rank) implements TitlePlace {
    }

    /** The whole script as written: its block and its options. */
    private final String text;
    private final Characters characters = new Characters();
    /** The take number of every character line. */
    private final Map<Line, Integer> takes = new IdentityHashMap<>();

    FountainizerSession(String text) {
        this.text = text;
    }

    @Override
    public Optional<TitlePlace> titlePlace(String key) {
        return Optional.ofNullable(TITLE_PLACES.get(key));
    }

    @Override
    public boolean isTransition(Line line) {
        return GERMAN_TRANSITION.matcher(line.getText()).matches();
    }

    @Override
    public boolean isCharacter(Line line) {
        String text = line.getText();
        int parPos = text.indexOf('(');
        String name = parPos > -1 ? text.substring(0, parPos) : text;
        boolean inCapitals = !name.isBlank() && name.chars().noneMatch(Character::isLowerCase);
        return inCapitals && !Characters.withoutEmphasis(name).endsWith(":") && characters.resolve(text) != null
                && !awaitsDialogue(line);
    }

    /** Whether dialogue must come in {@code line}: the line before, notes passed over, is a character or parenthetical. */
    private static boolean awaitsDialogue(Line line) {
        Line before = line.getPrev();
        while (before != null && before.getLineType() == LineType.COMMENT) {
            before = before.getPrev();
        }
        return before != null
                && (before.getLineType() == LineType.CHARACTER || before.getLineType() == LineType.PARENTHETICAL);
    }

    @Override
    public void lineRead(Line line, CharacterEdit edit) {
        if (line.getLineType() == LineType.CHARACTER) {
            takes.put(line, characters.speak(line.getText()));
            edit.setText(characters.shown(line.getText()));
        }
    }

    @Override
    public MetaData bodyRead(Content content, List<? extends Note> notes, Numbering numbering) {
        characters.note(FountainizerBlock.split(text).details());
        takes.forEach(numbering::setTakeNumber);
        return new FountainizerMetaData(content, characters, characters.sorted(ScriptOptions.of(text).sort()), notes);
    }

    @Override
    public void finish(Content content, Numbering numbering) {
        LineNumbers.number(content, takes, numbering);
    }
}
