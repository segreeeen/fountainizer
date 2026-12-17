package at.felixb.fountainizer.printer.html;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.printer.FilePrinter;
import at.felixb.fountainizer.core.api.printer.StringPrinter;
import at.felixb.fountainizer.core.api.printer.page.AddedPages;
import at.felixb.fountainizer.core.api.printer.page.PageContent;
import at.felixb.fountainizer.core.api.printer.page.Place;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;

import j2html.tags.DomContent;
import j2html.tags.specialized.DivTag;
import j2html.tags.specialized.HtmlTag;
import j2html.tags.specialized.PTag;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

import static j2html.TagCreator.*;

public class HtmlPrinter implements FilePrinter, StringPrinter {
    private Options options;
    /** The kinds of lines whose numbers are printed, read once per script. */
    private Set<LineType> numbered = Set.of();
    /** The marked characters of the script being printed, as {@link CharacterLine#colourOf} looks them up. */
    private Map<String, Rgb> marks = Map.of();
    /** The pages the caller adds, in the order they were given. */
    private final List<? extends AddedPages> added;

    /** A printer without added pages. */
    HtmlPrinter(Options options) {
        this(options, List.of());
    }

    HtmlPrinter(Options options, List<? extends AddedPages> added) {
        this.options = Objects.requireNonNull(options);
        this.added = List.copyOf(added);
    }

    @Override
    public void setOptions(Options options) {
        this.options = Objects.requireNonNull(options);
    }

    @Override
    public String printToString(ParserResult parserResult) {
        return createHtml(parserResult).render();
    }

    @Override
    public void printToFile(ParserResult parserResult, String outputFile) throws IOException {
        File file = new File(outputFile);
        FileOutputStream fos = new FileOutputStream(file);
        String html = createHtml(parserResult).render();

        fos.write(html.getBytes(StandardCharsets.UTF_8));
        fos.close();
    }

    private HtmlTag createHtml(ParserResult result) {
        String css = readCssFromResources();

        return html(
                head(
                        title(),
                        style(css),
                        style(HtmlPageLayout.css(options.pageLayout()))
                ),
                body(
                        createPages(result)
                )
        );
    }

    /**
     * The pages, set here in the order of the PDF: the title page, the added pages that go after it, the script on
     * pages, then the added pages that go after the script. The browser only shows them, no script runs in the page.
     */
    private DomContent createPages(ParserResult result) {
        Content content = result.content();
        DivTag document = div().withId("document").withClass("document")
                .attr("data-page-numbers", options.printPageNumber());
        if (options.printTitlePage() && !content.getTitlepageLines().isEmpty()) {
            document.with(div(createTitlePage(content.getTitlepageLines())).withClass("page titlepage"));
        }
        addedPages(Place.AFTER_TITLE_PAGE, result).forEach(document::with);
        PageLayout.HeaderFooter bars = options.pageLayout().headerFooter();
        int number = 1;
        for (List<DomContent> page : HtmlPages.fill(scriptElements(content), contentHeight())) {
            DivTag pageTag = div().withClass("page").with(page);
            for (HtmlHeaderFooter.Bar bar : HtmlHeaderFooter.Bar.values()) {
                if (HtmlHeaderFooter.prints(bars, bar)) {
                    pageTag.with(bar(bars, bar, content, number));
                }
            }
            if (options.printPageNumber() && !HtmlHeaderFooter.replacesPageNumber(bars)) {
                pageTag.with(div(Integer.toString(number)).withClass("page-number"));
            }
            number++;
            document.with(pageTag);
        }
        addedPages(Place.AFTER_SCRIPT, result).forEach(document::with);
        return document;
    }

    /** The pages of the added pages that go at {@code place}, set as {@link HtmlAddedPages} describes. */
    private List<DomContent> addedPages(Place place, ParserResult result) {
        List<PageContent> pages = new ArrayList<>();
        for (AddedPages pagesOfCaller : added) {
            if (pagesOfCaller.place() == place) {
                pages.addAll(pagesOfCaller.pages(result));
            }
        }
        return HtmlAddedPages.pages(pages, contentWidth(), contentHeight());
    }

    /** The header or the footer of page {@code number} of the script, its texts already shortened. */
    private DivTag bar(PageLayout.HeaderFooter bars, HtmlHeaderFooter.Bar bar, Content content, int number) {
        PageLayout layout = options.pageLayout();
        HtmlHeaderFooter.Row row = HtmlHeaderFooter.row(bars, bar, content, options.scriptName(), number,
                options.printPageNumber(), layout.paperWidth() - layout.margins().left() - layout.margins().right());
        return div(barText(row.left(), "left"), barText(row.center(), "center"), barText(row.right(), "right"))
                .withClass(bar == HtmlHeaderFooter.Bar.HEADER ? "page-bar page-header" : "page-bar page-footer");
    }

    /** A text of a bar in its column; nothing if it is empty. */
    private static DomContent barText(String text, String column) {
        return iff(!text.isEmpty(), span(text).withClass("page-bar-" + column));
    }

    /** Height of the content of a page in px: the paper without the top and bottom margin. */
    private double contentHeight() {
        PageLayout layout = options.pageLayout();
        return px(layout.paperHeight() - layout.margins().top() - layout.margins().bottom());
    }

    /** Width of the content of a page in px: the paper without the left and right margin. */
    private double contentWidth() {
        PageLayout layout = options.pageLayout();
        return px(layout.paperWidth() - layout.margins().left() - layout.margins().right());
    }

    private static double px(float points) {
        return points * HtmlPages.PX_PER_POINT;
    }


    private List<DomContent> createScript(Content content) {
        return scriptElements(content).stream().map(HtmlPages.Element::tag).toList();
    }

    /**
     * The elements of the script with their heights and margins, for {@link HtmlPages}. The lines are wrapped here,
     * so the browser does not wrap them again ({@code white-space: pre} in style.css).
     */
    private List<HtmlPages.Element> scriptElements(Content content) {
        marks = CharacterLine.byName(options.highlightedCharacters());
        numbered = options.numbered();
        List<HtmlPages.Element> elements = new ArrayList<>();
        Column page = new Column(contentWidth(), 1);
        boolean afterEmpty = true; // the start counts as an empty line
        boolean skipEmpty = false;
        boolean emptyPrinted = false; // the line printed last is empty, and no comment came after it
        for (Line current = content.getFirst(); current != null; current = current.getNext()) {
            LineType type = current.getLineType();
            if (type == LineType.COMMENT) {
                emptyPrinted = false;
                continue;
            }
            if (type == LineType.SECTION || type == LineType.SYNOPSIS) {
                // not printed; the empty lines after it go too where an empty line came before, so no gap doubles
                skipEmpty = afterEmpty;
                continue;
            }
            if (type == LineType.EMPTY && (skipEmpty || emptyPrinted && options.singleBlankLines())) {
                continue;
            }
            skipEmpty = false;
            afterEmpty = type == LineType.EMPTY;
            emptyPrinted = type == LineType.EMPTY;
            if (type == LineType.CHARACTER && current.isDualDialogue()) {
                DualDialogue dual = dualDialogue(current);
                if (dual != null) {
                    elements.add(dualElement(dual));
                    current = dual.last();
                    continue;
                }
            }
            HtmlPages.Element element = element(current, page);
            if (element != null) {
                elements.add(element);
            }
        }
        return elements;
    }

    /**
     * Where the lines are set: on the whole width of the page, or in a column of a dual dialogue.
     *
     * @param width the width in px
     * @param scale how much of their margins the elements keep: a column of a dual dialogue halves them, as the PDF
     */
    private record Column(double width, float scale) {
    }

    /** The element of a line of the script, set in {@code column}; none for a line that is not printed. */
    private HtmlPages.Element element(Line current, Column column) {
        return switch (current.getLineType()) {
            case EMPTY -> new HtmlPages.Element(p().withClass("empty"), HtmlPages.Role.SINGLE,
                    HtmlPages.LINE_HEIGHT, 0, 0);
            case CHARACTER -> textElement(current, () -> character(current), LineType.CHARACTER,
                    HtmlPages.Role.DIALOGUE_START, column);
            case DIALOGUE -> textElement(current, () -> p(attrs(".dialogue")), LineType.DIALOGUE,
                    HtmlPages.Role.IN_DIALOGUE, column);
            case PARENTHETICAL -> textElement(current, () -> p(attrs(".parenthetical")), LineType.PARENTHETICAL,
                    HtmlPages.Role.IN_DIALOGUE, column);
            case ACTION -> textElement(current, () -> p(attrs(".action")), LineType.ACTION, HtmlPages.Role.SINGLE, column);
            case TRANSITION -> textElement(current, () -> p(attrs(".transition")), LineType.TRANSITION,
                    HtmlPages.Role.SINGLE, column);
            case HEADING -> textElement(current, () -> p(attrs(".heading")), LineType.HEADING, HtmlPages.Role.SINGLE,
                    column);
            case CENTERED -> textElement(current, () -> p(attrs(".centered")), LineType.CENTERED,
                    HtmlPages.Role.SINGLE, column);
            case LYRICS -> isInDialogueBlock(current)
                    ? textElement(current, () -> p().withClass(lyricsClasses(current)), LineType.DIALOGUE,
                            HtmlPages.Role.IN_DIALOGUE, column)
                    : textElement(current, () -> p().withClass(lyricsClasses(current)), LineType.LYRICS,
                            HtmlPages.Role.SINGLE, column);
            case CUSTOM -> customElement(current);
            // empty: what follows starts a new page
            case PAGEBREAK -> new HtmlPages.Element(
                    div().withClass("pagebreak").attr(LINE_NR_ATTRIBUTE, current.getLineNr()),
                    HtmlPages.Role.PAGE_BREAK, 0, 0, 0);
            default -> null;
        };
    }

    /**
     * The two dialogues of a dual dialogue: the lines of the left one (its character and what belongs to it), the
     * lines of the right one, and the last line of the pair.
     */
    private record DualDialogue(List<Line> left, List<Line> right, Line last) {
    }

    /**
     * The dual dialogue that begins with the character {@code first}: its block, the empty lines after it, then the
     * block of the second character. None if no second character follows.
     */
    private static DualDialogue dualDialogue(Line first) {
        List<Line> left = new ArrayList<>();
        Line line = dualBlock(first, left);
        while (line != null && (line.getLineType() == LineType.EMPTY || !isPrinted(line))) {
            line = line.getNext();
        }
        if (line == null || line.getLineType() != LineType.CHARACTER || !line.isDualDialogue()) {
            return null;
        }
        List<Line> right = new ArrayList<>();
        dualBlock(line, right);
        return new DualDialogue(left, right, right.getLast());
    }

    /**
     * Adds the character {@code character} and the lines of its dual block to {@code lines}; gives the line after the
     * block. Lines that are not printed (notes) inside the block are skipped.
     */
    private static Line dualBlock(Line character, List<Line> lines) {
        lines.add(character);
        Line line = character.getNext();
        while (line != null && (!isPrinted(line) || line.isDualDialogue()
                && line.getLineType() != LineType.CHARACTER && line.getLineType() != LineType.EMPTY)) {
            if (isPrinted(line)) {
                lines.add(line);
            }
            line = line.getNext();
        }
        return line;
    }

    /** Whether a line of the script shows in the print: notes and other lines the printer skips do not. */
    private static boolean isPrinted(Line line) {
        return switch (line.getLineType()) {
            case EMPTY, CHARACTER, DIALOGUE, PARENTHETICAL, ACTION, TRANSITION, HEADING, CENTERED, LYRICS, CUSTOM,
                 PAGEBREAK -> true;
            default -> false;
        };
    }

    /**
     * A dual dialogue as one element: the two dialogues side by side, each in a column half as wide as the page,
     * with half the margins of its elements, as in the PDF. As high as the higher column; it is never split over two
     * pages.
     */
    private HtmlPages.Element dualElement(DualDialogue dual) {
        Column column = new Column(contentWidth() / 2, 0.5f);
        DivTag left = div().withClass("dual-left");
        DivTag right = div().withClass("dual-right");
        double height = Math.max(columnHeight(dual.left(), column, left), columnHeight(dual.right(), column, right));
        return new HtmlPages.Element(div(left, right).withClass("dual"), HtmlPages.Role.SINGLE, height, 0, 0);
    }

    /**
     * Puts the elements of {@code lines} into {@code tag}; gives their height with their margins. Margins of
     * neighbours collapse; those at the top and bottom stay inside the column, which is a flex item.
     */
    private double columnHeight(List<Line> lines, Column column, DivTag tag) {
        double height = 0;
        double marginBefore = 0;
        boolean first = true;
        for (Line line : lines) {
            HtmlPages.Element element = element(line, column);
            if (element == null) {
                continue;
            }
            tag.with(element.tag());
            height += (first ? element.marginTop() : Math.max(marginBefore, element.marginTop())) + element.height();
            marginBefore = element.marginBottom();
            first = false;
        }
        return height + marginBefore;
    }

    /**
     * A line of text: {@code tag} with the wrapped text of the line, in the column of {@code column} (its margins
     * from the page layout, as in HtmlPageLayout).
     */
    private HtmlPages.Element textElement(Line line, Supplier<PTag> tag, LineType type, HtmlPages.Role role,
                                          Column column) {
        PageLayout.Spacing spacing = options.pageLayout().spacing(type);
        if (column.scale() == 1) {
            return textElement(line, tag, spacing, role, column.width());
        }
        // in a column of a dual dialogue: the margins of the type, scaled, written on the element itself
        PageLayout.Spacing scaled = new HtmlPageLayout.Scaled(spacing.left() * column.scale(),
                spacing.right() * column.scale(), spacing.before(), spacing.after(), spacing.alignment());
        return textElement(line, () -> tag.get().withStyle(HtmlPageLayout.declarations(scaled)), scaled, role,
                column.width());
    }

    /** The number printed beside {@code line}: the parser's, if its kind is numbered; a scene's own number always. */
    private Optional<String> numberOf(Line line) {
        LineType type = line.getLineType();
        boolean printed = numbered.contains(type) || type == LineType.HEADING && line.getSceneNumber().isPresent();
        return printed ? line.getNumber() : Optional.empty();
    }

    /**
     * A line of a type of a parser extension: a paragraph of the classes {@code custom} and {@code custom-<id>}.
     * Its margins and alignment are written on the paragraph itself, as the types of a script are known only here.
     */
    private HtmlPages.Element customElement(Line line) {
        PageLayout.Spacing spacing = options.pageLayout().spacing(line);
        String id = line.getCustomType().map(type -> type.id()).orElse("");
        return textElement(line,
                () -> p().withClasses("custom", "custom-" + id).withStyle(HtmlPageLayout.declarations(spacing)),
                spacing, HtmlPages.Role.SINGLE, contentWidth());
    }

    /**
     * A line of text: a paragraph made by {@code tag} with the wrapped text of the line, with the margins of
     * {@code spacing}, in a column {@code available} px wide. It can be split between its wrapped lines; a part after
     * the first has no number and no top margin.
     */
    private HtmlPages.Element textElement(Line line, Supplier<PTag> tag, PageLayout.Spacing spacing,
                                          HtmlPages.Role role, double available) {
        int width = HtmlPages.charactersIn(available - px(spacing.left()) - px(spacing.right()));
        // headings and transitions are printed in capitals (CSS text-transform): wrapped as such
        boolean capitals = line.getLineType() == LineType.HEADING || line.getLineType() == LineType.TRANSITION;
        List<TextPart> parts = line.getLineType() == LineType.CHARACTER ? markedParts(line) : textParts(line);
        Wrapped text = wrapped(parts, width, capitals);
        double marginTop = px(spacing.before());
        double marginBottom = px(spacing.after());
        if (line.getLineType() == LineType.LYRICS) {
            Line next = nextSkippingComments(line);
            if (next != null && next.getLineType() == LineType.LYRICS) {
                marginBottom = 0; // p.lyrics.song-continues
            }
            Line before = prevSkippingComments(line);
            if (before != null && before.getLineType() == LineType.LYRICS) {
                marginTop = 0; // p.lyrics.song-continues + p.lyrics
            }
        }
        HtmlPages.Part part = (from, to) -> {
            PTag paragraph = tag.get();
            if (from == 0) {
                withNumber(line, spacing, paragraph);
            } else {
                paragraph.attr(CONTINUED_ATTRIBUTE);
            }
            return withLineNr(paragraph.with(text.lines(from, to)), line);
        };
        return new HtmlPages.Element(part.lines(0, text.count()), role, text.count() * HtmlPages.LINE_HEIGHT,
                marginTop, marginBottom, part);
    }

    /** Adds the number of {@code line} to {@code tag}, if it has one that is printed. */
    private void withNumber(Line line, PageLayout.Spacing spacing, PTag tag) {
        // the number in the margins the page layout names for the type: on the left its gap away from the text column,
        // on the right its mirror image, as far from the right edge of the paper as the left one from the left edge
        numberOf(line).ifPresent(number -> {
            PageLayout.NumberPlace place = options.pageLayout().numberPlace(line.getLineType());
            if (place.side() != PageLayout.NumberSide.RIGHT) {
                tag.with(span(number).withClass("line-number")
                        .withStyle("right: calc(100% + " + Math.round(px(place.gap()) + px(spacing.left())) + "px)"));
            }
            if (place.side() != PageLayout.NumberSide.LEFT) {
                PageLayout.Margins margins = options.pageLayout().margins();
                long fromRight = Math.round(px(place.gap()) + px(spacing.right())
                        + px(margins.right()) - px(margins.left()));
                tag.with(span(number).withClass("line-number").withStyle("left: calc(100% "
                        + (fromRight < 0 ? "- " + -fromRight : "+ " + fromRight) + "px)"));
            }
        });
    }

    /** A piece of text and how it is emphasized. */
    private interface TextPart {
        String text();

        default DomContent emphasized(String text) {
            return j2html.TagCreator.text(text);
        }
    }

    private record PlainPart(String text) implements TextPart {
    }

    private record StylizedPart(StylizedTextPart part) implements TextPart {
        @Override
        public String text() {
            return part.getText();
        }

        @Override
        public DomContent emphasized(String text) {
            return HtmlPrinter.emphasized(part, text);
        }
    }

    /** A piece of a part, put in a {@code <mark>} of {@code colour} unless that is null. */
    private record MarkedPart(TextPart part, String text, Rgb colour) implements TextPart {
        @Override
        public DomContent emphasized(String text) {
            DomContent content = part.emphasized(text);
            return colour == null ? content : mark(content).withStyle("background-color: "
                    + HtmlPageLayout.hex(colour));
        }
    }

    /**
     * The text parts of a line over a dialogue, cut where a name begins and ends, so that each marked character
     * ({@link Options#highlightedCharacters()}) has its name with its extension in a {@code <mark>} of its colour.
     */
    private List<TextPart> markedParts(Line line) {
        List<TextPart> parts = textParts(line);
        Map<String, Rgb> colours = marks;
        if (colours.isEmpty()) {
            return parts;
        }
        String text = parts.stream().map(TextPart::text).collect(Collectors.joining());
        Rgb[] colourAt = new Rgb[text.length()];
        for (CharacterLine.Speaker speaker : CharacterLine.speakers(text)) {
            CharacterLine.colourOf(speaker.name(), colours)
                    .ifPresent(colour -> Arrays.fill(colourAt, speaker.start(), speaker.end(), colour));
        }
        List<TextPart> marked = new ArrayList<>();
        int offset = 0;
        for (TextPart part : parts) {
            String partText = part.text();
            int from = 0;
            for (int i = 1; i <= partText.length(); i++) { // a new piece where the colour changes
                if (i == partText.length() || colourAt[offset + i] != colourAt[offset + from]) {
                    marked.add(new MarkedPart(part, partText.substring(from, i), colourAt[offset + from]));
                    from = i;
                }
            }
            offset += partText.length();
        }
        return marked;
    }

    private static List<TextPart> textParts(Line line) {
        List<TextPart> parts = new ArrayList<>();
        for (StylizedTextPart part : line.getRichString().getStylizedTextParts()) {
            if (!part.isComment()) {
                parts.add(new StylizedPart(part));
            }
        }
        return parts;
    }

    /** Text wrapped into lines: the HTML of every line. */
    private record Wrapped(List<List<DomContent>> all) {

        /** How many lines. */
        int count() {
            return all.size();
        }

        /** The HTML of the lines {@code from} (inclusive) to {@code to} (exclusive), separated by {@code <br>}. */
        List<DomContent> lines(int from, int to) {
            List<DomContent> html = new ArrayList<>();
            for (int i = from; i < to; i++) {
                if (i > from) {
                    html.add(br());
                }
                html.addAll(all.get(i));
            }
            return html;
        }
    }

    /**
     * {@code parts} wrapped into lines of at most {@code width} characters ({@link HtmlPages#wrap}); in capitals
     * if {@code capitals}. A break within an emphasized part splits it in two.
     */
    private static Wrapped wrapped(List<? extends TextPart> parts, int width, boolean capitals) {
        List<String> texts = parts.stream()
                .map(part -> capitals ? part.text().toUpperCase(Locale.ROOT) : part.text())
                .toList();
        List<Integer> breaks = HtmlPages.wrap(String.join("", texts), width);
        List<List<DomContent>> lines = new ArrayList<>();
        List<DomContent> html = new ArrayList<>();
        lines.add(html);
        int offset = 0;
        int next = 0;
        for (int i = 0; i < parts.size(); i++) {
            String text = texts.get(i);
            int from = 0;
            while (next < breaks.size() && breaks.get(next) < offset + text.length()) {
                int cut = breaks.get(next) - offset;
                if (cut > from) {
                    html.add(parts.get(i).emphasized(text.substring(from, cut)));
                }
                html = new ArrayList<>();
                lines.add(html);
                from = cut;
                next++;
            }
            if (from < text.length()) {
                html.add(parts.get(i).emphasized(text.substring(from)));
            }
            offset += text.length();
        }
        return new Wrapped(lines);
    }

    /**
     * The text of a line with its emphasis, like the PDF prints it: {@code "Jim is **very** angry"} gives
     * {@code Jim is <strong>very</strong> angry}. Bold becomes {@code <strong>}, italic {@code <em>}, underline
     * {@code <u>}; the markup characters are not printed.
     */
    static List<DomContent> formattedText(Line line) {
        List<DomContent> parts = new ArrayList<>();
        for (StylizedTextPart part : line.getRichString().getStylizedTextParts()) {
            if (!part.isComment()) {
                parts.add(emphasized(part));
            }
        }
        return parts;
    }

    private static DomContent emphasized(StylizedTextPart part) {
        return emphasized(part, part.getText());
    }

    private static DomContent emphasized(StylizedTextPart part, String text) {
        DomContent content = text(text);
        if (part.isUnderline()) {
            content = u(content);
        }
        if (part.isItalic()) {
            content = em(content);
        }
        if (part.isBold()) {
            content = strong(content);
        }
        return content;
    }

    /**
     * Name of the attribute that holds the line of the original text ({@link Line#getLineNr()}, counted from 0).
     * An editor can use it to find the element of a source line, e.g. to scroll a preview to the cursor.
     */
    static final String LINE_NR_ATTRIBUTE = "data-line";
    /** Marks the part of a paragraph that goes on at the top of the next page (style.css: no top margin). */
    static final String CONTINUED_ATTRIBUTE = "data-continued";

    /**
     * A character line without its text, as the PDF prints it: set apart as {@link Options#characterStyle()} says.
     * Its take number and the marked names come with the text ({@link #numberOf(Line)}, {@link #markedParts}).
     */
    private PTag character(Line line) {
        StringBuilder classes = new StringBuilder(".character");
        for (TextEmphasis emphasis : options.characterStyle()) { // as the options say: bold, italic, underlined
            classes.append(".name-").append(emphasis.name().toLowerCase(Locale.ROOT));
        }
        PTag tag = p(attrs(classes.toString()));
        return tag; // the text follows, wrapped (textElement)
    }

    private static PTag withLineNr(PTag tag, Line l) {
        return tag.attr(LINE_NR_ATTRIBUTE, l.getLineNr());
    }

    /**
     * CSS classes of a lyric line: {@code in-dialogue} if a character sings it (printed in the dialogue column, kept
     * in the dialogue block when paginating), {@code song-continues} if the next line is lyrics as well (no gap
     * between the lines of one song).
     */
    static String lyricsClasses(Line l) {
        String classes = "lyrics";
        if (isInDialogueBlock(l)) {
            classes += " in-dialogue";
        }
        Line next = nextSkippingComments(l);
        if (next != null && next.getLineType() == LineType.LYRICS) {
            classes += " song-continues";
        }
        return classes;
    }

    /** True if {@code l} follows a character, dialogue or parenthetical, with only lyrics (and comments) in between. */
    static boolean isInDialogueBlock(Line l) {
        Line prev = prevSkippingComments(l);
        while (prev != null && prev.getLineType() == LineType.LYRICS) {
            prev = prevSkippingComments(prev);
        }
        if (prev == null) {
            return false;
        }
        LineType t = prev.getLineType();
        return t == LineType.CHARACTER || t == LineType.DIALOGUE || t == LineType.PARENTHETICAL;
    }

    /** The line before {@code l}, passing over lines that are never printed: notes, sections and synopses. */
    private static Line prevSkippingComments(Line l) {
        Line p = l.hasPrev() ? l.getPrev() : null;
        while (p != null && isHidden(p)) {
            p = p.hasPrev() ? p.getPrev() : null;
        }
        return p;
    }

    /** The line after {@code l}, passing over lines that are never printed: notes, sections and synopses. */
    private static Line nextSkippingComments(Line l) {
        Line n = l.hasNext() ? l.getNext() : null;
        while (n != null && isHidden(n)) {
            n = n.hasNext() ? n.getNext() : null;
        }
        return n;
    }

    /** Whether {@code line} is never printed and does not count as a neighbour: a note, a section or a synopsis. */
    private static boolean isHidden(Line line) {
        LineType type = line.getLineType();
        return type == LineType.COMMENT || type == LineType.SECTION || type == LineType.SYNOPSIS;
    }

    /**
     * The title page as screenplays have it: title, credit, author(s) and source centered from a third
     * of the page down; contact, notes and copyright at the bottom left, the draft date at the bottom right. Every
     * entry (a key with its lines, which share their line type number) is a block of its own, so the style can keep
     * the entries an empty line apart.
     */
    private DomContent createTitlePage(Map<LineType, List<Line>> titlepageLines) {
        DivTag main = div(attrs(".titlepage_main"));
        addTitlePageEntries(main, titlepageLines.get(LineType.TITLEPAGE_TITLE), "titlepage_title");
        addTitlePageEntries(main, titlepageLines.get(LineType.TITLEPAGE_CENTERED), "titlepage_center");
        DivTag left = div(attrs(".titlepage_bottom_left"));
        addTitlePageEntries(left, titlepageLines.get(LineType.TITLEPAGE_LEFT), "titlepage_left");
        DivTag right = div(attrs(".titlepage_bottom_right"));
        addTitlePageEntries(right, titlepageLines.get(LineType.TITLEPAGE_RIGHT), "titlepage_right");
        return div(attrs(".titlepage"), main, div(attrs(".titlepage_bottom"), left, right));
    }

    /** Adds the entries of one part of the title page (none if {@code lines} is null), their lines with the class. */
    private static void addTitlePageEntries(DivTag part, List<Line> lines, String cssClass) {
        if (lines == null) {
            return;
        }
        DivTag entry = null;
        Integer entryNumber = null;
        for (Line line : lines) {
            if (entry == null || line.getLineTypeNumber() != entryNumber) {
                entry = div(attrs(".titlepage_entry"));
                entryNumber = line.getLineTypeNumber();
                part.with(entry);
            }
            entry.with(withLineNr(p().withClass(cssClass).with(formattedText(line)), line));
        }
    }

    private String readCssFromResources() {
        try (InputStream in = HtmlPrinter.class.getResourceAsStream("/at/felixb/fountainizer/printer/html/style.css")) {
            if (in == null) throw new IllegalStateException("Resource not found");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


}
