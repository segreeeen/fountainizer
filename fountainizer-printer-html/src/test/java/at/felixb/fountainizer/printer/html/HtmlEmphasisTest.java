package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import j2html.tags.DomContent;
import org.junit.jupiter.api.Test;

import java.util.Optional;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Emphasis is printed as HTML, like in the PDF; the markup characters of the script are not printed. */
class HtmlEmphasisTest {

    private record StubLine(StylizedText getRichString) implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public int getSectionLevel() { return 0; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        @Override public LineType getLineType() { return LineType.ACTION; }
        @Override public Optional<String> getNumber() { return Optional.empty(); }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return 0; }
        @Override public boolean emptyText() { return false; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return "**raw** text with markup"; }
        @Override public Line getPrev() { return null; }
        @Override public Line getNext() { return null; }
        @Override public boolean hasNext() { return false; }
        @Override public boolean hasPrev() { return false; }
    }

    private static String render(StubText.Part... parts) {
        return HtmlPrinter.formattedText(new StubLine(StubText.of(parts))).stream()
                .map(DomContent::render)
                .collect(Collectors.joining());
    }

    private static StubText.Part part(String text, boolean bold, boolean italic, boolean underline) {
        return new StubText.Part(text, bold, italic, underline, false);
    }

    @Test
    void emphasisBecomesHtml() {
        assertEquals("Jim is <strong>very</strong> <em>angry</em> and <u>loud</u>.", render(
                part("Jim is ", false, false, false),
                part("very", true, false, false),
                part(" ", false, false, false),
                part("angry", false, true, false),
                part(" and ", false, false, false),
                part("loud", false, false, true),
                part(".", false, false, false)));
    }

    @Test
    void combinedEmphasis() {
        assertEquals("<strong><em><u>all three</u></em></strong>", render(part("all three", true, true, true)));
    }

    @Test
    void commentsAreNotPrinted() {
        assertEquals("Jim sits.", render(
                part("Jim sits.", false, false, false),
                new StubText.Part("a note", false, false, false, true)));
    }

    @Test
    void textIsEscaped() {
        assertEquals("&lt;b&gt; &amp; co", render(part("<b> & co", false, false, false)));
    }
}
