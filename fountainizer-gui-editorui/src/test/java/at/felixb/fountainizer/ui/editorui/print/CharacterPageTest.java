package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.printer.page.Alignment;
import at.felixb.fountainizer.core.api.printer.page.Block;
import at.felixb.fountainizer.core.api.printer.page.Cell;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.printer.page.Width;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.script.Parsers;

import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The character page the editor adds to a print, described for the printers. */
class CharacterPageTest {

    private static final String SCRIPT = """
            INT. HOUSE - DAY

            JIM
            Hello.

            ALICE
            Hi.

            JIM
            Bye.

            /* Fountainizer: Characters

            JIM
            Gender: male
            Traits: storyteller, charming
            */
            """;

    private static List<? extends PageContent> pages(String text) {
        PrintOptions options = ScriptOptions.of(text).toOptions();
        return new CharacterPage(options).pages(Parsers.create(options).parse(text));
    }

    private static List<String> texts(Block block) {
        return block.rows().stream().flatMap(row -> row.cells().stream()).map(Cell::text).toList();
    }

    @Test
    void theHeadingThenEachCharacterWithItsTakes() {
        List<? extends PageContent> pages = pages(SCRIPT);
        assertEquals(1, pages.size());
        PageContent page = pages.getFirst();
        assertEquals(List.of(Width.FIT, Width.FILL, Width.FIT), page.columns().stream().map(c -> c.width()).toList());
        Cell heading = page.blocks().getFirst().rows().getFirst().cells().getFirst();
        assertEquals(Messages.get(MessageKey.CHARACTERS_PAGE_HEADING).toUpperCase(Messages.locale()), heading.text());
        assertEquals(3, heading.span());
        assertEquals(Alignment.CENTER, heading.alignment());
        assertEquals(Set.of(TextEmphasis.BOLD), heading.emphasis());

        Block alice = page.blocks().get(1); // sorted by name
        List<? extends Cell> nameRow = alice.rows().getFirst().cells();
        assertEquals("ALICE", nameRow.get(0).text());
        assertEquals(2, nameRow.get(0).span());
        assertEquals(Set.of(TextEmphasis.BOLD), nameRow.get(0).emphasis());
        assertEquals(Messages.get(MessageKey.CHARACTERS_PAGE_TAKES, 1), nameRow.get(1).text());
        assertEquals(2, nameRow.get(1).column());
        assertEquals(Alignment.RIGHT, nameRow.get(1).alignment());
        assertEquals(1, alice.spaceBefore(), "an empty line below the heading");
        assertEquals(1, alice.rows().size(), "nothing noted, only the name");
    }

    @Test
    void theNotedDetailsInTheLanguageOfTheEditor() {
        Block jim = pages(SCRIPT).getFirst().blocks().get(2);
        assertEquals(List.of("JIM", Messages.get(MessageKey.CHARACTERS_PAGE_TAKES, 2),
                Messages.get(MessageKey.CHARACTERS_FIELD_GENDER) + ":", Messages.get(MessageKey.CHARACTERS_GENDER_MALE),
                Messages.get(MessageKey.CHARACTERS_FIELD_TRAITS) + ":", "storyteller, charming"), texts(jim));
        Cell label = jim.rows().get(1).cells().get(0);
        assertEquals(Set.of(TextEmphasis.ITALIC), label.emphasis());
        Cell value = jim.rows().get(1).cells().get(1);
        assertEquals(1, value.column());
        assertEquals(2, value.span(), "across the rest of the line");
        assertEquals(1, jim.spaceBefore(), "an empty line between the characters, as details are printed");
    }

    @Test
    void onlyTheChosenDetailsAndCompactWithoutAny() {
        String withoutDetails = SCRIPT.replace("/* Fountainizer: Characters", """
                /* Fountainizer
                Options: characters without gender, characters without traits, characters without background

                Characters:""");
        List<? extends Block> blocks = pages(withoutDetails).getFirst().blocks();
        assertEquals(List.of("JIM", Messages.get(MessageKey.CHARACTERS_PAGE_TAKES, 2)), texts(blocks.get(2)));
        assertEquals(0, blocks.get(2).spaceBefore(), "compact: no empty line between the characters");
    }

    @Test
    void nothingWhenSwitchedOffOrWithoutCharacters() {
        String off = SCRIPT.replace("/* Fountainizer: Characters", """
                /* Fountainizer
                Options: no character page

                Characters:""");
        assertTrue(pages(off).isEmpty());
        assertTrue(pages("INT. HOUSE - DAY\n\nJim sits.\n").isEmpty());
        assertEquals(Place.AFTER_TITLE_PAGE, new CharacterPage(ScriptOptions.DEFAULTS.toOptions()).place());
    }
}
