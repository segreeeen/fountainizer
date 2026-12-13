package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.ui.editorui.editor.StyledSpan;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.stream.StreamSupport;

/** The highlighting as the editor shows it: split into its lines, compared with what a line shows already. */
final class StyleSpanLines {

    private StyleSpanLines() {
    }

    /**
     * The spans split into lines of these lengths, without the line breaks; none if they do not fit the lines (the
     * highlighting never has spans across a line break, so then the text is not the one they were made for).
     */
    static Optional<List<List<StyledSpan>>> byLine(List<StyledSpan> spans, List<Integer> lineLengths) {
        int lineCount = lineLengths.size();
        List<List<StyledSpan>> lines = new ArrayList<>(lineCount);
        int span = 0;
        for (int line = 0; line < lineCount; line++) { // by line of the text
            List<StyledSpan> spansOfLine = new ArrayList<>();
            int left = lineLengths.get(line);
            while (left > 0) { // positions in the line
                if (span >= spans.size() || spans.get(span).length() > left) {
                    return Optional.empty();
                }
                StyledSpan piece = spans.get(span++);
                spansOfLine.add(piece);
                left -= piece.length();
            }
            while (span < spans.size() && spans.get(span).length() == 0) { // empty spans at the end of the line
                span++;
            }
            if (line < lineCount - 1) {
                if (span >= spans.size() || spans.get(span).length() != 1) {
                    return Optional.empty();
                }
                span++; // the line break
            }
            lines.add(spansOfLine);
        }
        return span == spans.size() ? Optional.of(lines) : Optional.empty();
    }

    /** Whether a line shows these styles already: equal styles side by side count as one span. */
    static boolean sameStyles(StyleSpans<Collection<String>> shown, List<StyledSpan> wanted) {
        return merged(shown(shown)).equals(merged(wanted));
    }

    static StyleSpans<Collection<String>> toStyleSpans(List<StyledSpan> spans) {
        StyleSpansBuilder<Collection<String>> builder = new StyleSpansBuilder<>();
        if (spans.isEmpty()) {
            builder.add(List.of(), 0); // the builder needs at least one span, also for an empty text
        }
        spans.forEach(span -> builder.add(span.styles(), span.length()));
        return builder.create();
    }

    private static List<StyledSpan> shown(StyleSpans<Collection<String>> shown) {
        return StreamSupport.stream(shown.spliterator(), false)
                .map(span -> new StyledSpan(span.getLength(), List.copyOf(span.getStyle())))
                .toList();
    }

    /** Without empty spans, and neighbors with equal styles joined. */
    static List<StyledSpan> merged(List<StyledSpan> spans) {
        List<StyledSpan> merged = new ArrayList<>(spans.size());
        spans.stream().filter(span -> span.length() > 0).forEach(span -> {
            if (!merged.isEmpty() && merged.getLast().styles().equals(span.styles())) {
                merged.set(merged.size() - 1, new StyledSpan(merged.getLast().length() + span.length(), span.styles()));
            } else {
                merged.add(span);
            }
        });
        return merged;
    }
}
