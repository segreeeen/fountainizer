package at.example.sounds;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.parsing.Marker;
import at.felixb.fountainizer.plugin.script.Mark;
import at.felixb.fountainizer.plugin.script.MarkStyle;

import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

/**
 * A marker: a sound or a piece of music without a description gets a wavy line, with a tooltip that says what is
 * missing. The editor runs it on the plugin's thread after every parse, with the text that was parsed, and replaces
 * the marks of the run before with the new ones.
 */
final class EmptySounds implements Marker {

    /** Orange, a fixed color: the palette has no role for warnings. */
    private static final MarkStyle STYLE = MarkStyle.wavy(Color.hex("#e08a00"));

    private final ResourceBundle messages;

    EmptySounds(ResourceBundle messages) {
        this.messages = messages;
    }

    @Override
    public List<Mark> marks(String text, ParserResult parsed) {
        List<Integer> lineStarts = lineStarts(text);
        List<Mark> marks = new ArrayList<>();
        for (Line line : parsed.content()) {
            boolean sound = SoundLines.isSound(line);
            if ((sound || SoundLines.isMusic(line)) && line.getText().isBlank()
                    && line.getLineNr() < lineStarts.size()) {
                int from = lineStarts.get(line.getLineNr());
                int to = lineEnd(text, from);
                if (to > from) {
                    marks.add(Mark.of(from, to, STYLE,
                            messages.getString(sound ? "mark.emptySound" : "mark.emptyMusic")));
                }
            }
        }
        return marks;
    }

    /** Where each line of {@code text} starts, by the number of the line from 0. */
    static List<Integer> lineStarts(String text) {
        List<Integer> starts = new ArrayList<>();
        starts.add(0);
        for (int i = 0; i < text.length(); i++) {
            if (text.charAt(i) == '\n') {
                starts.add(i + 1);
            }
        }
        return starts;
    }

    /** Where the line that starts at {@code from} ends, without spaces at its end. */
    static int lineEnd(String text, int from) {
        int end = text.indexOf('\n', from);
        if (end < 0) {
            end = text.length();
        }
        while (end > from && Character.isWhitespace(text.charAt(end - 1))) {
            end--;
        }
        return end;
    }
}
