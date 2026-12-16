package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;
import at.felixb.fountainizer.core.api.printer.page.Alignment;
import at.felixb.fountainizer.core.api.printer.page.Block;
import at.felixb.fountainizer.core.api.printer.page.Cell;
import at.felixb.fountainizer.core.api.printer.page.Column;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.printer.page.Row;
import at.felixb.fountainizer.core.api.printer.page.Width;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.details.Gender;

import java.util.ArrayList;
import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Objects;
import java.util.Set;

/**
 * The page of the characters, which the editor adds to every print after the title page, if the options say so and
 * the script has characters. It has three columns: the names of the details, as wide as the widest; their texts; and
 * the takes, as wide as the widest. At the top stands the heading, centered, bold and in capitals. Each character is
 * a block: its name in bold across the first two columns and its takes flush right, then a row for each detail chosen
 * in the options that is noted for it, the name of the detail in italics and its text across the rest of the line.
 * An empty line stands between the characters if any of them has one of the chosen details noted; else the list is
 * compact. The words are in the language of the editor.
 */
public final class CharacterPage implements AddedPages {

    private static final int LABEL = 0;
    private static final int TEXT = 1;
    private static final int TAKES = 2;

    private record PageColumn(Width width) implements Column {
    }

    private record Text(String text, int column, int span, Alignment alignment, Set<TextEmphasis> emphasis)
            implements Cell {
    }

    private record Line(List<Text> cells) implements Row {
    }

    private record Group(int spaceBefore, List<Line> rows) implements Block {
    }

    private record Page(List<PageColumn> columns, List<Group> blocks) implements PageContent {
    }

    private static final List<PageColumn> COLUMNS = List.of(new PageColumn(Width.FIT), new PageColumn(Width.FILL),
            new PageColumn(Width.FIT));

    private final boolean printed;
    private final Set<CharacterPageDetail> details;

    /** The character page as {@code options} want it: whether it is printed, and which details it shows. */
    public CharacterPage(Options options) {
        this.printed = options.printCharacterPage();
        Set<CharacterPageDetail> chosen = EnumSet.noneOf(CharacterPageDetail.class);
        chosen.addAll(options.characterPageDetails());
        this.details = chosen;
    }

    @Override
    public Place place() {
        return Place.AFTER_TITLE_PAGE;
    }

    /** The page for the characters of {@code script}, in the order of its metadata; none if it is not printed. */
    @Override
    public List<? extends PageContent> pages(ParserResult script) {
        List<? extends CharacterInfo> characters = script.metaData() == null ? List.of()
                : script.metaData().getCharacters();
        if (!printed || characters.isEmpty()) {
            return List.of();
        }
        boolean spaced = anyNoted(characters);
        List<Group> blocks = new ArrayList<>();
        String heading = Messages.get(MessageKey.CHARACTERS_PAGE_HEADING).toUpperCase(Messages.locale());
        blocks.add(new Group(0, List.of(new Line(List.of(
                new Text(heading, LABEL, 3, Alignment.CENTER, Set.of(TextEmphasis.BOLD)))))));
        for (CharacterInfo character : characters) {
            // one empty line below the heading; between the characters only if details are printed
            int spaceBefore = blocks.size() == 1 || spaced ? 1 : 0;
            blocks.add(new Group(spaceBefore, rows(character)));
        }
        return List.of(new Page(COLUMNS, blocks));
    }

    /** The rows of one character: its name and takes, then each chosen detail that is noted for it. */
    private List<Line> rows(CharacterInfo character) {
        List<Line> rows = new ArrayList<>();
        rows.add(new Line(List.of(
                new Text(character.getDisplayName(), LABEL, 2, Alignment.LEFT, Set.of(TextEmphasis.BOLD)),
                new Text(Messages.get(MessageKey.CHARACTERS_PAGE_TAKES, character.getTakes()), TAKES, 1,
                        Alignment.RIGHT, Set.of()))));
        for (CharacterPageDetail detail : details) {
            String value = value(detail, character);
            if (!value.isBlank()) {
                rows.add(new Line(List.of(
                        new Text(label(detail) + ":", LABEL, 1, Alignment.LEFT, Set.of(TextEmphasis.ITALIC)),
                        new Text(value, TEXT, 2, Alignment.LEFT, Set.of()))));
            }
        }
        return rows;
    }

    /** Whether any of {@code characters} has one of the chosen details noted. */
    private boolean anyNoted(Collection<? extends CharacterInfo> characters) {
        return characters.stream().anyMatch(character -> details.stream()
                .anyMatch(detail -> !value(detail, character).isBlank()));
    }

    /** The name of {@code detail} in the language of the editor. */
    private static String label(CharacterPageDetail detail) {
        return Messages.get(switch (detail) {
            case GENDER -> MessageKey.CHARACTERS_FIELD_GENDER;
            case TRAITS -> MessageKey.CHARACTERS_FIELD_TRAITS;
            case BACKGROUND -> MessageKey.CHARACTERS_FIELD_BACKGROUND;
        });
    }

    /** What is noted of {@code detail} for {@code character}, a gender in the language of the editor; empty if none. */
    private static String value(CharacterPageDetail detail, CharacterInfo character) {
        String value = switch (detail) {
            case GENDER -> Gender.toShown(Objects.requireNonNullElse(character.getGenderText(), ""));
            case TRAITS -> character.getTraits();
            case BACKGROUND -> character.getBackground();
        };
        return Objects.requireNonNullElse(value, "");
    }
}
