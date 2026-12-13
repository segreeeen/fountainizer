package at.felixb.fountainizer.ui.editorui.editor;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.TreeSet;

/** Lays style classes over parts of a highlighting, where those parts may overlap. */
public final class SpanOverlay {

    /** Style classes for the text from {@code start} to {@code end}. */
    public record Range(int start, int end, List<String> styles) {
    }

    private SpanOverlay() {
    }

    /**
     * {@code spans} with the classes of every range added to the text it covers, after the classes the text has; where
     * ranges overlap, the text gets the classes of all of them, in the order of {@code ranges}. The spans are cut where
     * a range starts or ends; empty ranges and the parts of ranges beyond the spans are left out.
     */
    public static List<StyledSpan> over(List<StyledSpan> spans, List<Range> ranges) {
        if (ranges.isEmpty()) {
            return spans;
        }
        TreeSet<Integer> cuts = new TreeSet<>();
        int length = 0;
        for (StyledSpan span : spans) {
            cuts.add(length);
            length += span.length();
        }
        cuts.add(length);
        for (Range range : ranges) {
            if (range.start() < range.end()) {
                cuts.add(Math.clamp(range.start(), 0, length));
                cuts.add(Math.clamp(range.end(), 0, length));
            }
        }
        List<Integer> byStart = new ArrayList<>(); // indexes of ranges, by where they start
        for (int i = 0; i < ranges.size(); i++) {
            if (ranges.get(i).start() < ranges.get(i).end()) {
                byStart.add(i);
            }
        }
        byStart.sort(Comparator.comparingInt(i -> ranges.get(i).start()));

        List<StyledSpan> result = new ArrayList<>(cuts.size());
        TreeSet<Integer> active = new TreeSet<>(); // indexes of the ranges over the piece, in their given order
        int nextRange = 0;
        int span = 0;
        int spanEnd = spans.isEmpty() ? 0 : spans.get(0).length();
        Integer start = cuts.first();
        for (Integer end = cuts.higher(start); end != null; start = end, end = cuts.higher(end)) {
            while (spanEnd <= start) { // positions in the text
                span++;
                spanEnd += spans.get(span).length();
            }
            while (nextRange < byStart.size() && ranges.get(byStart.get(nextRange)).start() <= start) {
                active.add(byStart.get(nextRange++));
            }
            int pieceStart = start;
            active.removeIf(i -> ranges.get(i).end() <= pieceStart);
            List<String> styles = spans.get(span).styles();
            if (!active.isEmpty()) {
                styles = new ArrayList<>(styles);
                for (int i : active) {
                    styles.addAll(ranges.get(i).styles());
                }
                styles = List.copyOf(styles);
            }
            result.add(new StyledSpan(end - start, styles));
        }
        return result;
    }
}
