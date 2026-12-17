package at.felixb.fountainizer.ui.editorui.help;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.script.ScriptProcessor;
import at.felixb.fountainizer.ui.editorui.settings.Shortcuts;
import javafx.application.Platform;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The example script and the guide, in both languages. */
class HelpPagesTest {

    @BeforeAll
    static void startJavaFx() {
        try {
            Platform.startup(() -> { });
        } catch (IllegalStateException e) {
            // started by another test
        }
    }

    @ParameterizedTest
    @CsvSource({"de, Beispiel", "en, Example", "fr, Example"})
    void theExampleShowsEveryElementOfFountain(String language, String name) {
        String text = HelpPages.example(Locale.of(language));
        ParserResult parsed = new ScriptProcessor().process(text).parsed();
        List<Line> lines = StreamSupport.stream(parsed.content().spliterator(), false).toList();

        Set<LineType> types = EnumSet.noneOf(LineType.class);
        lines.forEach(line -> types.add(line.getLineType()));
        assertTrue(types.containsAll(EnumSet.of(LineType.TITLEPAGE_TITLE, LineType.TITLEPAGE_CENTERED,
                LineType.TITLEPAGE_RIGHT, LineType.TITLEPAGE_LEFT, LineType.HEADING, LineType.ACTION,
                LineType.CHARACTER, LineType.DIALOGUE, LineType.PARENTHETICAL, LineType.TRANSITION, LineType.LYRICS,
                LineType.CENTERED, LineType.PAGEBREAK, LineType.COMMENT)), "all of them: " + types);

        String[] source = text.split("\n", -1);
        assertTrue(lines.stream().anyMatch(line -> line.getLineType() == LineType.CHARACTER
                && source[line.getLineNr()].endsWith("^")), "dual dialogue");
        assertTrue(lines.stream().anyMatch(line -> line.getLineType() == LineType.CHARACTER
                && source[line.getLineNr()].contains(" + ")), "a group");
        assertTrue(lines.stream().anyMatch(line -> line.getLineType() == LineType.CHARACTER
                && source[line.getLineNr()].startsWith("@")), "a character forced with @");
        assertTrue(lines.stream().anyMatch(line -> line.getLineType() == LineType.HEADING
                && source[line.getLineNr()].startsWith(".")), "a scene heading forced with a dot");
        assertTrue(text.contains("[[") && text.contains("/*"), "a note and the boneyard");
        assertTrue(text.contains("**") && text.contains("_") && text.contains("***"), "emphasis");

        assertEquals(name, ScriptDocument.placeholderName(parsed, text), "the name of its tab");
    }

    @ParameterizedTest
    @CsvSource({"de, Tastenkürzel", "en, Shortcuts"})
    void theGuideListsTheShortcutsAsTheyAreSet(String language, String heading) {
        String guide = HelpPages.guide(Locale.of(language), Shortcuts.current());
        assertFalse(guide.contains(HelpPages.SHORTCUTS_MARK), "the list is in its place");
        assertTrue(guide.contains(heading));
        assertTrue(guide.contains("<table class=\"keys\">"), "a table of shortcuts");
        assertTrue(guide.contains("<kbd>F1</kbd>"), "the guide itself");
    }

    @ParameterizedTest
    @CsvSource({"de, Neu in Version", "en, New in version"})
    void everyLinkInTheGuideGoesToAPlaceInIt(String language, String newFeatures) {
        String guide = HelpPages.guide(Locale.of(language), Shortcuts.current());
        assertTrue(guide.contains(newFeatures), "what is new in this version");
        Matcher link = Pattern.compile("href=\"#([^\"]+)\" onclick=\"return go\\('([^']+)'\\)\"").matcher(guide);
        int links = 0;
        while (link.find()) {
            links++;
            assertEquals(link.group(1), link.group(2), "the link and its jump go to the same place");
            assertTrue(guide.contains("id=\"" + link.group(1) + "\""), "a place for #" + link.group(1));
        }
        assertTrue(links >= 15, "the contents and what is new: " + links);
    }
}
