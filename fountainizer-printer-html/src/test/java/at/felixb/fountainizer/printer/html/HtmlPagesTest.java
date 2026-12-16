package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Title page and character page are printed as set in the options, as in the PDF, but never as empty pages. */
class HtmlPagesTest {

    private record StubLine(LineType type, int lineNr, String text) implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        @Override public LineType getLineType() { return type; }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return lineNr; }
        @Override public boolean emptyText() { return false; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return text; }
        @Override public Line getPrev() { return null; }
        @Override public Line getNext() { return null; }
        @Override public boolean hasNext() { return false; }
        @Override public boolean hasPrev() { return false; }
        @Override public StylizedText getRichString() { return StubText.plain(text); }
        @Override public Optional<String> getNumber() { return Optional.empty(); }
    }

    private record StubContent(Map<LineType, List<Line>> titlePage) implements Content {
        @Override public Map<String, List<Line>> getCustomTitlePageFields() { return Map.of(); }
        @Override public Map<String, List<Line>> getTitlePageFields() { return Map.of(); }
        @Override public Line get(int i) { return null; }
        @Override public Line getFirst() { return null; }
        @Override public Optional<Line> getNext(Line l) { return Optional.empty(); }
        @Override public Optional<Line> getPrev(Line l) { return Optional.empty(); }
        @Override public int getLineCount() { return 0; }
        @Override public Map<LineType, List<Line>> getTitlepageLines() { return titlePage; }
        @Override public Iterator<Line> iterator() { return Collections.emptyIterator(); }
    }

    private record StubCharacter(String getDisplayName, int getTakes, String getTraits) implements CharacterInfo {
        @Override public String getGenderText() { return ""; }
        @Override public String getBackground() { return ""; }
        StubCharacter(String name, int takes) {
            this(name, takes, "");
        }

        @Override public int getGender() { return 0; }
        @Override public boolean isEmpty() { return false; }
        @Override public int getAge() { return 0; }
        @Override public String getName() { return getDisplayName.toLowerCase(); }
        @Override public Integer getFirstTake() { return 1; }
        @Override public Integer getLastTake() { return getTakes; }
    }

    private record StubMetaData(List<StubCharacter> getCharacters) implements MetaData {
        @Override public List<? extends Note> getNotes() { return List.of(); }
        @Override public Map<String, Integer> getCustomCounts() { return Map.of(); }
        @Override public Map<String, Object> getExtras() { return Map.of(); }
        @Override public int getCharacterLines() { return 0; }
        @Override public int getHeading() { return 0; }
        @Override public int getDialogue() { return 0; }
        @Override public int getParenthetical() { return 0; }
        @Override public int getTransition() { return 0; }
        @Override public int getAction() { return 0; }
        @Override public int getLyrics() { return 0; }
        @Override public int getCentered() { return 0; }
        @Override public int getEmpty() { return 0; }
        @Override public String resolveCharacterAbbreviation(String text) { return null; }
    }

    private record StubResult(Content content, MetaData metaData) implements ParserResult {
    }

    private static final Line TITLE = new StubLine(LineType.TITLEPAGE_TITLE, 0, "Big Fish");

    private static final ParserResult SCRIPT = new StubResult(
            new StubContent(Map.of(LineType.TITLEPAGE_TITLE, List.of(TITLE))),
            new StubMetaData(List.of(new StubCharacter("McCLANE", 12, "tired, brave"), new StubCharacter("ALICE", 3))));

    private static String print(boolean titlePage, boolean characterPage) {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(titlePage);
        options.setPrintCharacterPage(characterPage);
        options.setCharacterPageDetails(java.util.Set.of());
        return new HtmlPrinter(options).printToString(SCRIPT);
    }

    @Test
    void bothPagesInPdfOrder() {
        String html = print(true, true);
        int title = html.indexOf("Big Fish");
        int index = html.indexOf("<h1 class=\"characterpage_heading\">");
        assertTrue(title >= 0 && index > title, "title page before character page: " + html);
        int mcclane = html.indexOf("<strong class=\"character_name_text\">McCLANE</strong>"
                + "<span class=\"character_takes\">12 Takes</span>");
        int alice = html.indexOf("<strong class=\"character_name_text\">ALICE</strong>"
                + "<span class=\"character_takes\">3 Takes</span>");
        assertTrue(mcclane > index && alice > mcclane, "characters as written, in the order of the metadata: " + html);
        assertFalse(html.contains("class=\"character_detail\""), "no details unless chosen: " + html);
        assertTrue(html.contains("class=\"characterpage_list\""), "compact without details: " + html);
    }

    @Test
    void detailsChosenArePrintedWhereNoted() {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(true);
        options.setCharacterPageDetails(java.util.Set.of(at.felixb.fountainizer.core.api.types.CharacterPageDetail.TRAITS,
                at.felixb.fountainizer.core.api.types.CharacterPageDetail.GENDER));
        String html = new HtmlPrinter(options).printToString(SCRIPT);

        assertTrue(html.contains("tired, brave</span>"), html);
        assertTrue(html.contains("class=\"characterpage_list spaced\""), "an empty line between characters: " + html);
        assertTrue(html.indexOf("tired, brave") < html.indexOf(">ALICE<"), "under its character: " + html);
        assertFalse(html.contains("character_label\" style=\"width: 15ch\">Gender:</span><span"),
                "nothing for what is not noted: " + html);
    }

    @Test
    void pagesCanBeSwitchedOff() {
        String html = print(false, false);
        assertFalse(html.contains("Big Fish"), html);
        assertFalse(html.contains("<h1 class=\"characterpage_heading\">"), html);
        assertFalse(html.contains("class=\"titlepage\""), html);
        assertFalse(html.contains("class=\"characterpage\""), html);
    }

    @Test
    void noTitlePageWithoutTitlePageLines() {
        TestOptions options = new TestOptions();
        options.setPrintTitlePage(true);
        String html = new HtmlPrinter(options).printToString(
                new StubResult(new StubContent(Map.of()), new StubMetaData(List.of())));
        assertFalse(html.contains("class=\"titlepage\""), html);
    }

    @Test
    void noCharacterPageWithoutCharacters() {
        TestOptions options = new TestOptions();
        options.setPrintCharacterPage(true);
        String html = new HtmlPrinter(options).printToString(
                new StubResult(new StubContent(Map.of()), new StubMetaData(List.of())));
        assertFalse(html.contains("<h1 class=\"characterpage_heading\">"), html);
    }
}
