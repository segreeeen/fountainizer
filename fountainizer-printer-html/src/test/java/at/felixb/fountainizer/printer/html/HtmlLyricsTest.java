package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedText;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.HeadingType;
import at.felixb.fountainizer.core.api.types.LineType;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Lyrics sung inside dialogue go into the dialogue column; the lines of one song have no gap between them. */
class HtmlLyricsTest {

    /** Minimal line, linked to its neighbors by {@link #chain(LineType...)}. */
    private static final class StubLine implements Line {
        @Override public String getPlainText() { return java.util.Objects.requireNonNullElse(getText(), ""); }
        @Override public Optional<String> getSceneNumber() { return Optional.empty(); }
        @Override public int getSectionLevel() { return 0; }
        @Override public Optional<CustomLineType> getCustomType() { return Optional.empty(); }
        private final LineType type;
        private StubLine prev;
        private StubLine next;

        StubLine(LineType type) {
            this.type = type;
        }

        @Override public LineType getLineType() { return type; }
        @Override public HeadingType getHeadingType() { return null; }
        @Override public int getLineNr() { return 0; }
        @Override public boolean emptyText() { return type == LineType.EMPTY; }
        @Override public boolean isDualDialogue() { return false; }
        @Override public int getLineTypeNumber() { return 0; }
        @Override public String getText() { return "text"; }
        @Override public Line getPrev() { return prev; }
        @Override public Line getNext() { return next; }
        @Override public boolean hasNext() { return next != null; }
        @Override public boolean hasPrev() { return prev != null; }
        @Override public StylizedText getRichString() { return null; }
        @Override public Optional<String> getNumber() { return Optional.empty(); }
    }

    private static List<StubLine> chain(LineType... types) {
        List<StubLine> lines = Arrays.stream(types).map(StubLine::new).toList();
        for (int i = 1; i < lines.size(); i++) {
            lines.get(i - 1).next = lines.get(i);
            lines.get(i).prev = lines.get(i - 1);
        }
        return lines;
    }

    @Test
    void lyricsInDialogue() {
        List<StubLine> l = chain(LineType.CHARACTER, LineType.LYRICS, LineType.COMMENT, LineType.LYRICS,
                LineType.DIALOGUE);
        assertEquals("lyrics in-dialogue song-continues", HtmlPrinter.lyricsClasses(l.get(1)));
        assertEquals("lyrics in-dialogue", HtmlPrinter.lyricsClasses(l.get(3)));
    }

    @Test
    void lyricsAfterDialogueAndParenthetical() {
        assertEquals("lyrics in-dialogue",
                HtmlPrinter.lyricsClasses(chain(LineType.CHARACTER, LineType.DIALOGUE, LineType.LYRICS).get(2)));
        assertEquals("lyrics in-dialogue",
                HtmlPrinter.lyricsClasses(chain(LineType.CHARACTER, LineType.PARENTHETICAL, LineType.LYRICS).get(2)));
    }

    @Test
    void standaloneLyrics() {
        List<StubLine> l = chain(LineType.ACTION, LineType.EMPTY, LineType.LYRICS, LineType.LYRICS, LineType.EMPTY);
        assertEquals("lyrics song-continues", HtmlPrinter.lyricsClasses(l.get(2)));
        assertEquals("lyrics", HtmlPrinter.lyricsClasses(l.get(3)));
    }

    @Test
    void lyricsAreSetInItalics() throws java.io.IOException {
        try (java.io.InputStream css = HtmlPrinter.class.getResourceAsStream("style.css")) {
            String style = new String(css.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8);
            assertTrue(style.contains("p.lyrics { font-style: italic; }"), style);
        }
    }
}
