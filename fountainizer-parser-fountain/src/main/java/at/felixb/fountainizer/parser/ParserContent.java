package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Function;
import java.util.regex.Pattern;

class ParserContent implements Content {
    private final ArrayList<Line> parserContent = new ArrayList<>(1000);
    private final Map<LineType, List<Line>> titlePageLines;
    /** The lines of the keys of the title page of extensions, by key, in the order the keys come. */
    private final Map<String, List<Line>> customTitlePageFields = new LinkedHashMap<>();
    /** The lines of every key of the title page with a value, by the normalized key. */
    private final Map<String, List<Line>> titlePageFields = new LinkedHashMap<>();
    /** The markup of the parser's extensions, which every line gets. */
    private List<InlineMarkup> inlineMarkups = List.of();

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

    /** The number of the first line of the text (see PreProcessing). */
    int firstLineNr() {
        return firstLineNr;
    }

    /** The number of the first line of the body, after the title page and the empty line that ends it. */
    int bodyStartLineNr() {
        return firstLineNr + titleOffset;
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


    public Map<LineType, List<Line>> getTitlepageLines() {
        return this.titlePageLines;
    }

    ParserLine addLine(String text) {
        String setText = text.isEmpty() ? null : text;
        ParserLine l = new ParserLine(setText);
        l.setInlineMarkups(inlineMarkups);
        this.parserContent.add(l);

        l.setLineNr(this.currentLineNumber.getAndIncrement());
        l.setGetPrevLineFunction(this.getPreviousLineFunction);
        l.setGetNextLineFunction(this.getNextLineFunction);

        if (setText == null) return l;

        boolean hadComment = COMMENT_MARKER.matcher(setText).find();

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

    /** Every line added from now on gets {@code markups}, in the order they are tried. */
    void setInlineMarkups(List<InlineMarkup> markups) {
        this.inlineMarkups = List.copyOf(markups);
    }

    /** Adds {@code l} to the lines of {@code key}, a key of the title page of an extension. */
    void addCustomTitlePageLine(String key, Line l) {
        customTitlePageFields.computeIfAbsent(key, k -> new ArrayList<>()).add(l);
    }

    @Override
    public Map<String, List<Line>> getCustomTitlePageFields() {
        return Collections.unmodifiableMap(customTitlePageFields);
    }

    void addTitlePageField(String key, Line l) {
        titlePageFields.computeIfAbsent(key, k -> new ArrayList<>()).add(l);
    }

    @Override
    public Map<String, List<Line>> getTitlePageFields() {
        return Collections.unmodifiableMap(titlePageFields);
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

    /** Number of lines at the start (title page incl. the empty line after it) that do not belong to the body. */
    public void setTitleOffset(int linesBeforeBody) {
        this.titleOffset = linesBeforeBody;
    }
}
