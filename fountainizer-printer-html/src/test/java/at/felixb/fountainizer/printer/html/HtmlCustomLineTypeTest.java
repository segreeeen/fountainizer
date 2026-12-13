package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.MetaData;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertTrue;

/** A line of the type of a parser extension is printed as a paragraph of its own, with its spacing. */
class HtmlCustomLineTypeTest {

    private static final CustomLineType MUSIC = CustomLineType.builder("radio.music", "Music")
            .spacing(new PageLayout.Spacing(30, 0, 6, 0, PageLayout.Alignment.CENTER)).build();

    /** The one line of the script: music. */
    private static final Line MUSIC_LINE = new Line() {
        @Override public LineType getLineType() { return LineType.CUSTOM; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.of(MUSIC); }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return 0; }
        @Override public boolean emptyText() { return false; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return "A slow waltz."; }
        @Override public Line getPrev() { return null; }
        @Override public Line getNext() { return null; }
        @Override public boolean hasNext() { return false; }
        @Override public boolean hasPrev() { return false; }
        @Override public StylizedText getRichString() { return StubText.plain("A slow waltz."); }
    };

    private static String print() {
        HtmlOptions options = new HtmlOptions(false);
        options.setPrintCharacterPage(false);
        Content content = new Content() {
            @Override public Line get(int i) { return i == 0 ? MUSIC_LINE : null; }
            @Override public Line getFirst() { return MUSIC_LINE; }
            @Override public Optional<Line> getNext(Line l) { return Optional.empty(); }
            @Override public Optional<Line> getPrev(Line l) { return Optional.empty(); }
            @Override public int getLineCount() { return 1; }
            @Override public Map<LineType, List<Line>> getTitlepageLines() { return Map.of(); }
            @Override public Iterator<Line> iterator() { return List.of(MUSIC_LINE).iterator(); }
        };
        ParserResult result = new ParserResult() {
            @Override public Content content() { return content; }
            @Override public MetaData metaData() { return null; }
        };
        return new HtmlPrinter(options).printToString(result);
    }

    @Test
    void aCustomLineIsAParagraphWithItsClassesAndSpacing() {
        String html = print();
        assertTrue(html.contains("class=\"custom custom-radio.music\""), html);
        assertTrue(html.contains("style=\"margin: 8.00px 0.00px 0.00px 40.00px; text-align: center;\""), html);
        assertTrue(html.contains("A slow waltz."), html);
    }
}
