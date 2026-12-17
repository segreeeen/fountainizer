package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The two dialogues of a dual dialogue stand side by side, in two columns, as in the PDF. */
class HtmlDualDialogueTest {

    record DualLine(LineType type, boolean dual, int lineNr, String text, List<DualLine> all) implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public int getSectionLevel() { return 0; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        @Override public LineType getLineType() { return type; }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return lineNr; }
        @Override public boolean emptyText() { return type == LineType.EMPTY; }
        @Override public boolean isDualDialogue() { return dual; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return text; }
        @Override public Line getPrev() { return hasPrev() ? all.get(all.indexOf(this) - 1) : null; }
        @Override public Line getNext() { return hasNext() ? all.get(all.indexOf(this) + 1) : null; }
        @Override public boolean hasNext() { return all.indexOf(this) < all.size() - 1; }
        @Override public boolean hasPrev() { return all.indexOf(this) > 0; }
        @Override public StylizedText getRichString() { return StubText.plain(text); }
        /** A take has number 0; a paragraph of action and the like the count of its kind, as the parser numbers it. */
        @Override public Optional<String> getNumber() {
            if (type == LineType.CHARACTER) {
                return Optional.of("0");
            }
            int index = all.indexOf(this);
            if (type != LineType.ACTION || index > 0 && all.get(index - 1).type() == type) {
                return Optional.empty();
            }
            long before = all.subList(0, index).stream().filter(line -> line.type() == type)
                    .filter(line -> line.getNumber().isPresent()).count();
            return Optional.of(Long.toString(before + 1));
        }
    }

    private static String print(Object... typeDualText) {
        List<DualLine> all = new ArrayList<>();
        for (int i = 0; i < typeDualText.length; i += 3) {
            all.add(new DualLine((LineType) typeDualText[i], (Boolean) typeDualText[i + 1], all.size(),
                    (String) typeDualText[i + 2], all));
        }
        TestOptions options = new TestOptions();
        options.setPrintTakeNumbers(false);
        List<Line> lines = new ArrayList<>(all);
        return new HtmlPrinter(options).printToString(new HtmlLineNrTest.StubResult(new DualContent(lines)));
    }

    record DualContent(List<Line> lines) implements at.felixb.fountainizer.core.api.parser.Content {
        @Override public Map<String, List<Line>> getCustomTitlePageFields() { return Map.of(); }
        @Override public Map<String, List<Line>> getTitlePageFields() { return Map.of(); }
        @Override public Line get(int i) { return i < lines.size() ? lines.get(i) : null; }
        @Override public Line getFirst() { return lines.isEmpty() ? null : lines.get(0); }
        @Override public java.util.Optional<Line> getNext(Line l) { return java.util.Optional.ofNullable(l.getNext()); }
        @Override public java.util.Optional<Line> getPrev(Line l) { return java.util.Optional.ofNullable(l.getPrev()); }
        @Override public int getLineCount() { return lines.size(); }
        @Override public Map<LineType, List<Line>> getTitlepageLines() { return Map.of(); }
        @Override public java.util.Iterator<Line> iterator() { return lines.iterator(); }
    }

    @Test
    void theTwoDialoguesStandSideBySide() {
        String html = print(
                LineType.CHARACTER, true, "BRAD",
                LineType.DIALOGUE, true, "Hello.",
                LineType.EMPTY, false, "",
                LineType.CHARACTER, true, "ANNA",
                LineType.PARENTHETICAL, true, "(quietly)",
                LineType.DIALOGUE, true, "Hello yourself.",
                LineType.EMPTY, false, "",
                LineType.ACTION, false, "They part.");
        Matcher dual = Pattern.compile("<div class=\"dual\"><div class=\"dual-left\">(.*?)</div>"
                + "<div class=\"dual-right\">(.*?)</div></div>", Pattern.DOTALL).matcher(html);
        assertTrue(dual.find(), html);
        assertTrue(dual.group(1).contains("BRAD") && dual.group(1).contains("Hello."), dual.group(1));
        assertFalse(dual.group(1).contains("ANNA"), dual.group(1));
        assertTrue(dual.group(2).contains("ANNA") && dual.group(2).contains("(quietly)")
                && dual.group(2).contains("Hello yourself."), dual.group(2));
        // what follows the pair is set on the whole width again
        assertTrue(html.indexOf("They part.") > dual.end(), html);
        // the editor still finds every line
        assertTrue(dual.group(2).contains("data-line=\"5\""), dual.group(2));
    }

    @Test
    void aCharacterWithoutASecondOneIsSetAsUsual() {
        String html = print(
                LineType.CHARACTER, true, "BRAD",
                LineType.DIALOGUE, true, "Hello.",
                LineType.EMPTY, false, "",
                LineType.ACTION, false, "Nobody answers.");
        assertFalse(html.contains("class=\"dual\""), html);
        assertEquals(1, html.split("BRAD", -1).length - 1, html);
    }
}
