package at.felixb.fountainizer.ui.editorui.parser.dialect;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.parser.FountainParserFactory;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Notes ([[ … ]]) are for the writer and not printed, like boneyard. */
class NoteTest {

    private static Content parse(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text).content();
    }

    private static List<? extends Note> notes(String text) {
        return FountainParserFactory.create(FountainizerDialect.INSTANCE, List.of()).parse(text).metaData().getNotes();
    }

    /** Text, line, column, end line, end column. */
    private static String where(Note note) {
        return note.getText() + "@" + note.getLine() + ":" + note.getColumn() + "-" + note.getEndLine() + ":"
                + note.getEndColumn();
    }

    private static List<LineType> types(Content c) {
        List<LineType> types = new ArrayList<>();
        for (int i = 0; i < c.getLineCount(); i++) {
            types.add(c.get(i).getLineType());
        }
        return types;
    }

    @Test
    void noteInALineIsTakenOut() {
        Content c = parse("Anna geht. [[hier kürzen]] Sie bleibt stehen.");
        assertEquals("Anna geht. Sie bleibt stehen.", c.get(0).getText());
    }

    @Test
    void lineWithOnlyANoteIsAComment() {
        Content c = parse("Some action.\n\nALICE\n[[louder?]]\nHello.");
        assertEquals(List.of(LineType.ACTION, LineType.EMPTY, LineType.CHARACTER, LineType.COMMENT, LineType.DIALOGUE),
                types(c));
        assertEquals("Hello.", c.get(4).getText());
    }

    @Test
    void noteOverTwoLinesKeepsTheLineNumbers() {
        Content c = parse("Some action. [[a note\nover two lines]]\n\nMore action.");
        assertEquals("Some action.", c.get(0).getText());
        assertEquals(LineType.COMMENT, c.get(1).getLineType());
        assertEquals(3, c.get(3).getLineNr());
        assertEquals("More action.", c.get(3).getText());
    }

    @Test
    void anEmptyLineEndsWhatCouldBeANote() {
        // an unclosed [[ stays text, it does not hide the script up to a later ]]
        Content c = parse("Action [[ without end.\n\nMore action. [[a note]]");
        assertEquals("Action [[ without end.", c.get(0).getText());
        assertEquals("More action.", c.get(2).getText());
    }

    // ---- The notes with where they are (MetaData#getNotes) ----

    @Test
    void notesWithLineAndColumnInTheirOrder() {
        List<? extends Note> notes = notes("Anna geht. [[hier kürzen]] Sie bleibt.\n\nALICE\n[[lauter?]]\nHallo.");
        assertEquals(List.of("hier kürzen@0:11-0:26", "lauter?@3:0-3:11"), notes.stream().map(NoteTest::where).toList());
    }

    @Test
    void aNoteOverTwoLinesEndsInTheSecond() {
        List<? extends Note> notes = notes("Some action. [[a note\nover two lines]]\n\nMore action.");
        assertEquals(List.of("a note\nover two lines@0:13-1:16"), notes.stream().map(NoteTest::where).toList());
    }

    @Test
    void linesCountLikeTheLinesOfTheTextAlsoAfterEmptyLinesAtTheStart() {
        List<? extends Note> notes = notes("\n\nAction.\n\nMore. [[x]]");
        assertEquals(List.of("x@4:6-4:11"), notes.stream().map(NoteTest::where).toList());
    }

    @Test
    void boneyardIsNoNote() {
        List<? extends Note> notes = notes("/* cut\n\nscene */\nAction. [[keep]]");
        assertEquals(List.of("keep@3:8-3:16"), notes.stream().map(NoteTest::where).toList());
    }

    @Test
    void notesOnTheTitlePageAreLeftOut() {
        List<? extends Note> notes = notes("Title: Das Urteil [[Arbeitstitel]]\nAuthor: Jemand\n\nAction. [[eins]]");
        assertEquals(List.of("eins@3:8-3:16"), notes.stream().map(NoteTest::where).toList());
    }

    @Test
    void aScriptWithoutNotesHasNone() {
        assertEquals(List.of(), notes("INT. HAUS - TAG\n\nNichts."));
    }
}
