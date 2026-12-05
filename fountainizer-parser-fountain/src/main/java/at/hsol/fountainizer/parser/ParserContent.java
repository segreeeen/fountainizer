package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

class ParserContent implements Content {
    private final ArrayList<Line> parserContent = new ArrayList<>(1000);
    private final Map<LineType, List<Line>> titlePageLines;
    private final Map<Integer, CommentInfo> commentInfos = new HashMap<>();
    /** Next comment id. Ids are unique per parse and never negative, so the marker pattern always matches. */
    private int nextCommentId = 0;

    Function<ParserLine, ParserLine> getPreviousLineFunction;
    Function<ParserLine, ParserLine> getNextLineFunction;

    private final AtomicInteger currentLineNumber = new AtomicInteger(0);
    private static final Pattern COMMENT_MARKER = Pattern.compile("\\[!fzr\\[(\\d+)]!]");
    /** One or more markers together with the whitespace around them. */
    private static final Pattern COMMENT_MARKERS_WITH_SPACE = Pattern.compile("\\s*(?:\\[!fzr\\[\\d+]!]\\s*)+");

    private int titleOffset = 0;
    /** Line number of the first line: empty lines removed at the start of the text (see PreProcessing). */
    private int firstLineNr = 0;

    public Line get(int index) {
        int indexOffset = index + titleOffset;
        if (indexOffset >= 0 && indexOffset < this.parserContent.size())
            return this.parserContent.get(indexOffset);
        return null;
    }

    @Override
    public Line getFirst() {
        return get(0);
    }

    public Optional<Line> getNext(Line l) {
        return this.getIfPresent(indexOf(l) + 1);
    }

    /** Position in the list. Line numbers are those of the original text, which starts {@link #firstLineNr} earlier. */
    private int indexOf(Line l) {
        return l.getLineNr() - firstLineNr;
    }

    void setFirstLineNr(int firstLineNr) {
        this.firstLineNr = firstLineNr;
        this.currentLineNumber.set(firstLineNr);
    }

    public Iterator<Line> iterator() {
        return this.parserContent.iterator();
    }

    public Optional<Line> getPrev(Line l) {
        return this.getIfPresent(indexOf(l) - 1);
    }

    private Optional<Line> getIfPresent(int i) {
        if (i >= this.parserContent.size())
            return Optional.empty();
        if (i < 0) return Optional.empty();

        return Optional.ofNullable(this.parserContent.get(i));
    }


    public int getLineCount() {
        return this.parserContent.size() - titleOffset;
    }

    public boolean prevLineIsEmpty(Line l) {
        if (l.hasPrev())
            return l.getPrev().emptyText();
        return true;
    }

    public boolean nextLineIsEmpty(Line l) {
        if (l.hasNext())
            return l.getNext().emptyText();
        return true;
    }

    public boolean hasNext(Line l) {
        return l.hasNext();
    }


    public Map<LineType, List<Line>> getTitlepageLines() {
        return this.titlePageLines;
    }

    ParserLine addLine(String text) {
        String setText = text.isEmpty() ? null : text;
        ParserLine l = new ParserLine(setText);
        this.parserContent.add(l);

        l.setLineNr(this.currentLineNumber.getAndIncrement());
        l.setGetPrevLineFunction(this.getPreviousLineFunction);
        l.setGetNextLineFunction(this.getNextLineFunction);

        if (setText == null) return l;

        Matcher mm = COMMENT_MARKER.matcher(setText);
        boolean hadComment = false;

        while (mm.find()) {
            hadComment = true;
            String id = mm.group(1);
            CommentInfo info = commentInfos.get(Integer.parseInt(id));
            if (info != null) {
                l.addCommentReference(Integer.parseInt(id)); //there can not be an error here since the code is fountainizer created
                info.setStartPos(mm.start());
            }
        }

        String withoutComments = removeCommentMarkers(setText);
        l.setText(withoutComments);
        if (hadComment && withoutComments.isEmpty()) {
            // Only comments on this line: it must not count as an empty line (see ParserLine#prevSkippingComments).
            l.setType(LineType.COMMENT);
        }

        return l;
    }

    /**
     * Removes comment markers. The whitespace around them collapses to a single space (none if there was none):
     * "word [marker] word" becomes "word word" (not "word  word"), "word[marker]word" becomes "wordword".
     */
    static String removeCommentMarkers(String text) {
        return COMMENT_MARKERS_WITH_SPACE.matcher(text)
                .replaceAll(m -> COMMENT_MARKER.matcher(m.group()).replaceAll("").isEmpty() ? "" : " ")
                .trim();
    }

    public int addComment(CommentInfo comment) {
        int id = nextCommentId++;
        commentInfos.put(id, comment);
        return id;
    }

    public void addTitlePageLine(LineType t, Line l) {
        List<Line> lines = this.titlePageLines.computeIfAbsent(t, k -> new ArrayList());
        lines.add(l);
    }


    ParserContent(Options options) {
        this.getPreviousLineFunction = (line ->
                (ParserLine) getPrev(line).orElse(null));
        this.getNextLineFunction = (line ->
                (ParserLine) getNext(line).orElse(null));
        this.titlePageLines = new HashMap<>();
    }

    public void removeAll(List<ParserLine> titleParserLines) {
        this.parserContent.removeAll(titleParserLines);
    }

    /** Number of lines at the start (title page incl. the empty line after it) that do not belong to the body. */
    public void setTitleOffset(int linesBeforeBody) {
        this.titleOffset = linesBeforeBody;
    }
}
