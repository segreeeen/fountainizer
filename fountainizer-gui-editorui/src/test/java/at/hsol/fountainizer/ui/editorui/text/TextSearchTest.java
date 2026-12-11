package at.hsol.fountainizer.ui.editorui.text;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.ui.editorui.editor.StyledSpan;
import at.hsol.fountainizer.ui.editorui.script.ScriptProcessor;
import at.hsol.fountainizer.ui.editorui.text.LineTypes;
import at.hsol.fountainizer.ui.editorui.text.TextSearch;
import org.junit.jupiter.api.Test;

import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Searching and replacing in the text of a script. */
class TextSearchTest {

    private static final String SCRIPT = String.join("\n",
            "INT. WILL'S ROOM - NIGHT", "", "WILL", "Where is William?", "", "Will walks in.");

    private static List<TextSearch.Match> find(String text, boolean caseSensitive, boolean wholeWords,
                                               Set<TextSearch.Element> elements) {
        ScriptProcessor.ProcessedScript processed = new ScriptProcessor().process(SCRIPT);
        Map<Integer, LineType> types = LineTypes.of(processed.parsed().content());
        return TextSearch.find(SCRIPT, new TextSearch.Query(text, caseSensitive, wholeWords, elements), types);
    }

    private static List<String> found(List<TextSearch.Match> matches) {
        return matches.stream().map(m -> SCRIPT.substring(m.start(), m.end())).toList();
    }

    @Test
    void caseIsIgnoredUnlessAsked() {
        assertEquals(List.of("WILL", "WILL", "Will", "Will"), found(find("will", false, false, Set.of())));
        assertEquals(List.of("Will", "Will"), found(find("Will", true, false, Set.of())));
    }

    @Test
    void wholeWordsLeaveOutLongerWords() {
        assertEquals(4, find("will", false, false, Set.of()).size());
        assertEquals(List.of("WILL", "WILL", "Will"), found(find("will", false, true, Set.of())),
                "William is not Will; WILL'S counts, the apostrophe ends the word");
    }

    @Test
    void elementsKeepTheSearchToTheirLines() {
        assertEquals(List.of(5), find("will", false, false, Set.of(TextSearch.Element.HEADING)).stream()
                .map(TextSearch.Match::start).toList());
        assertEquals(List.of("WILL"), found(find("will", false, false, Set.of(TextSearch.Element.CHARACTER))));
        assertEquals(List.of("WILL", "Will"), found(find("will", false, false,
                Set.of(TextSearch.Element.CHARACTER, TextSearch.Element.DIALOGUE))));
    }

    @Test
    void nothingToFindFindsNothing() {
        assertEquals(List.of(), find("", false, false, Set.of()));
        assertEquals(List.of(), find("Edward", false, false, Set.of()));
    }

    @Test
    void replaceAllPutsTheReplacementInEveryPlace() {
        List<TextSearch.Match> matches = find("will", false, true, Set.of());
        assertEquals("INT. BOB'S ROOM - NIGHT\n\nBOB\nWhere is William?\n\nBOB walks in.",
                TextSearch.replaceAll(SCRIPT, matches, "BOB"));
    }

    @Test
    void theNextPlaceIsFromTheCursorAndWrapsAround() {
        List<TextSearch.Match> matches = List.of(new TextSearch.Match(2, 4), new TextSearch.Match(10, 12));
        assertEquals(0, TextSearch.nextFrom(matches, 0));
        assertEquals(1, TextSearch.nextFrom(matches, 5));
        assertEquals(0, TextSearch.nextFrom(matches, 11));
        assertEquals(1, TextSearch.previousFrom(matches, 1));
        assertEquals(0, TextSearch.previousFrom(matches, 9));
    }

    @Test
    void theMarksCutTheSpansWhereAPlaceStartsAndEnds() {
        List<StyledSpan> spans = List.of(new StyledSpan(6, List.of("a")), new StyledSpan(4, List.of("b")));
        List<StyledSpan> marked = TextSearch.marked(spans,
                List.of(new TextSearch.Match(1, 3), new TextSearch.Match(5, 8)), 1);
        assertEquals(List.of(
                new StyledSpan(1, List.of("a")),
                new StyledSpan(2, List.of("a", "find-match")),
                new StyledSpan(2, List.of("a")),
                new StyledSpan(1, List.of("a", "find-match", "find-current")),
                new StyledSpan(2, List.of("b", "find-match", "find-current")),
                new StyledSpan(2, List.of("b"))), marked);
    }
}
