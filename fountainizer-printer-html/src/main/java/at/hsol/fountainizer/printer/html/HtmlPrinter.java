package at.hsol.fountainizer.printer.html;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.parser.StylizedTextPart;
import at.hsol.fountainizer.core.api.printer.FilePrinter;
import at.hsol.fountainizer.core.api.printer.StringPrinter;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.core.api.types.PageLayout;
import j2html.tags.DomContent;
import j2html.tags.specialized.DivTag;
import j2html.tags.specialized.PTag;
import j2html.tags.specialized.HtmlTag;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static j2html.TagCreator.*;

public class HtmlPrinter implements FilePrinter, StringPrinter {
    private HtmlOptions options;

    HtmlPrinter(HtmlOptions options) {
        this.options = options;
    }

    @Override
    public void setOptions(Options options) {
        this.options = (HtmlOptions) options;
    }

    @Override
    public String printToString(ParserResult parserResult) {
        if (options == null) {
            this.options = new HtmlOptions(false);
        }

        return createHtml(parserResult).render();
    }

    @Override
    public void printToFile(ParserResult parserResult, String outputFile) throws IOException {
        if (options == null) {
            this.options = new HtmlOptions(false);
        }

        File file = new File(outputFile);
        FileOutputStream fos = new FileOutputStream(file);
        String html;
        if (this.options.isInnerHtmlOnly()) {
            html = createScriptContent(parserResult).render();
        } else {
            html = createHtml(parserResult).render();
        }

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
     * The pages, set here (spec, 6.10): title page, character pages and the script on pages, in the order of the
     * PDF; the browser only shows them, no script runs in the page.
     */
    private DomContent createPages(ParserResult result) {
        Content content = result.content();
        List<? extends CharacterInfo> characters = result.metaData() == null ? List.of()
                : result.metaData().getCharacters();
        DivTag document = div().withId("document").withClass("document")
                .attr("data-page-numbers", options.printPageNumber());
        if (options.printTitlePage() && !content.getTitlepageLines().isEmpty()) {
            document.with(div(createTitlePage(content.getTitlepageLines())).withClass("page titlepage"));
        }
        if (options.printCharacterPage() && !characters.isEmpty()) {
            createCharacterPages(characters).forEach(document::with);
        }
        int number = 1;
        for (List<DomContent> page : HtmlPages.fill(scriptElements(content), contentHeight())) {
            DivTag pageTag = div().withClass("page").with(page);
            if (options.printPageNumber()) {
                pageTag.with(div(Integer.toString(number)).withClass("page-number"));
            }
            number++;
            document.with(pageTag);
        }
        return document;
    }

    /** Height of the content of a page in px: the paper without the top and bottom margin. */
    private double contentHeight() {
        PageLayout layout = options.pageLayout();
        return px(layout.paper().height() - layout.margins().top() - layout.margins().bottom());
    }

    /** Width of the content of a page in px: the paper without the left and right margin. */
    private double contentWidth() {
        PageLayout layout = options.pageLayout();
        return px(layout.paper().width() - layout.margins().left() - layout.margins().right());
    }

    private static double px(float points) {
        return points * HtmlPages.PX_PER_POINT;
    }

    /**
     * Title page (if {@link Options#printTitlePage()} and the script has one), character page (if
     * {@link Options#printCharacterPage()} and the script has characters) and the script. Same order as in the PDF;
     * like the PDF, no empty pages.
     */
    private DomContent createScriptContent(ParserResult result) {
        Content content = result.content();
        List<? extends CharacterInfo> characters = result.metaData() == null ? List.of()
                : result.metaData().getCharacters();
        return div(
                iff(options.printTitlePage() && !content.getTitlepageLines().isEmpty(), div(
                        createTitlePage(content.getTitlepageLines())
                ).withClass("titlepage")),
                iff(options.printCharacterPage() && !characters.isEmpty(), div(
                        createCharacterPage(characters)
                ).withClass("characterpage")),
                each(createScript(content), s -> s)
        ).withId("script-content");
    }

    /** The character page as in the PDF (spec, 6.9): the heading, then name and takes of every character. */
    static DomContent createCharacterPage(List<? extends CharacterInfo> characters) {
        return characterBox(true, characters.stream().map(c -> characterRow(c, List.of(text(c.getDisplayName()))))
                .toList());
    }

    /**
     * The character pages (spec, 6.9): rows that do not fit continue on the next page, under the repeated column
     * heads, as in the PDF. A name too long for its column is wrapped.
     */
    private List<DomContent> createCharacterPages(List<? extends CharacterInfo> characters) {
        double available = contentHeight();
        double heading = HtmlPages.LINE_HEIGHT + 2.6 * HtmlPages.FONT_SIZE; // margin-bottom: 2.6em
        double heads = HtmlPages.LINE_HEIGHT + 0.2 * HtmlPages.FONT_SIZE + 1; // padding 0.2em, the line under them
        double firstRowSpace = 0.4 * HtmlPages.FONT_SIZE; // padding-top of the first row: 0.4em
        int nameWidth = HtmlPages.charactersIn(contentWidth() - 7 * HtmlPages.FONT_SIZE); // takes: 7em
        List<DomContent> pages = new ArrayList<>();
        List<DomContent> rows = new ArrayList<>();
        boolean withHeading = true;
        double used = heading + heads;
        for (CharacterInfo character : characters) {
            Wrapped name = wrapped(List.of(new PlainPart(character.getDisplayName())), nameWidth, false);
            double height = name.lines() * HtmlPages.LINE_HEIGHT + (rows.isEmpty() ? firstRowSpace : 0);
            if (!rows.isEmpty() && used + height > available) {
                pages.add(characterPage(withHeading, rows));
                withHeading = false;
                rows = new ArrayList<>();
                used = heads;
                height = name.lines() * HtmlPages.LINE_HEIGHT + firstRowSpace;
            }
            rows.add(characterRow(character, name.parts()));
            used += height;
        }
        pages.add(characterPage(withHeading, rows));
        return pages;
    }

    private static DomContent characterPage(boolean withHeading, List<DomContent> rows) {
        return div(characterBox(withHeading, rows)).withClass("page characterpage");
    }

    private static DomContent characterBox(boolean withHeading, List<DomContent> rows) {
        boolean german = Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage());
        return div(
                iff(withHeading, h1(german ? "Figuren" : "Characters").withClass("characterpage_heading")),
                table(
                        thead(tr(th("Name"), th("Takes"))),
                        tbody(each(rows, row -> row))
                ).withClass("characterpage_table")
        ).withClass("characterpage");
    }

    private static DomContent characterRow(CharacterInfo character, List<DomContent> name) {
        return tr(td(each(name, part -> part)), td(Integer.toString(character.getTakes())));
    }

    private List<DomContent> createScript(Content content) {
        return scriptElements(content).stream().map(HtmlPages.Element::tag).toList();
    }

    /**
     * The elements of the script with their heights and margins, for {@link HtmlPages}. The lines are wrapped here,
     * so the browser does not wrap them again ({@code white-space: pre} in style.css).
     */
    private List<HtmlPages.Element> scriptElements(Content content) {
        List<HtmlPages.Element> elements = new ArrayList<>();
        for (Line current = content.getFirst(); current != null; current = current.getNext()) {
            HtmlPages.Element element = switch (current.getLineType()) {
                case EMPTY -> new HtmlPages.Element(p().withClass("empty"), HtmlPages.Role.SINGLE,
                        HtmlPages.LINE_HEIGHT, 0, 0);
                case CHARACTER -> textElement(current, character(current), LineType.CHARACTER,
                        HtmlPages.Role.DIALOGUE_START);
                case DIALOGUE -> textElement(current, p(attrs(".dialogue")), LineType.DIALOGUE,
                        HtmlPages.Role.IN_DIALOGUE);
                case PARENTHETICAL -> textElement(current, p(attrs(".parenthetical")), LineType.PARENTHETICAL,
                        HtmlPages.Role.IN_DIALOGUE);
                case ACTION -> textElement(current, p(attrs(".action")), LineType.ACTION, HtmlPages.Role.SINGLE);
                case TRANSITION -> textElement(current, p(attrs(".transition")), LineType.TRANSITION,
                        HtmlPages.Role.SINGLE);
                case HEADING -> textElement(current, p(attrs(".heading")), LineType.HEADING, HtmlPages.Role.SINGLE);
                case CENTERED -> textElement(current, p(attrs(".centered")), LineType.CENTERED,
                        HtmlPages.Role.SINGLE);
                case LYRICS -> isInDialogueBlock(current)
                        ? textElement(current, p().withClass(lyricsClasses(current)), LineType.DIALOGUE,
                                HtmlPages.Role.IN_DIALOGUE)
                        : textElement(current, p().withClass(lyricsClasses(current)), LineType.LYRICS,
                                HtmlPages.Role.SINGLE);
                // empty: what follows starts a new page
                case PAGEBREAK -> new HtmlPages.Element(
                        div().withClass("pagebreak").attr(LINE_NR_ATTRIBUTE, current.getLineNr()),
                        HtmlPages.Role.PAGE_BREAK, 0, 0, 0);
                default -> null;
            };
            if (element != null) {
                elements.add(element);
            }
        }
        return elements;
    }

    /**
     * A line of text: {@code tag} with the wrapped text of the line, in the column of {@code column} (its margins
     * from the page layout, as in HtmlPageLayout).
     */
    private HtmlPages.Element textElement(Line line, PTag tag, LineType column, HtmlPages.Role role) {
        PageLayout.Spacing spacing = options.pageLayout().spacing(column);
        int width = HtmlPages.charactersIn(contentWidth() - px(spacing.left()) - px(spacing.right()));
        // headings and transitions are printed in capitals (CSS text-transform): wrapped as such
        boolean capitals = line.getLineType() == LineType.HEADING || line.getLineType() == LineType.TRANSITION;
        Wrapped text = wrapped(textParts(line), width, capitals);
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
        return new HtmlPages.Element(withLineNr(tag.with(text.parts()), line), role,
                text.lines() * HtmlPages.LINE_HEIGHT, marginTop, marginBottom);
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

    private static List<TextPart> textParts(Line line) {
        List<TextPart> parts = new ArrayList<>();
        for (StylizedTextPart part : line.getRichString().getStylizedTextParts()) {
            if (!part.isComment()) {
                parts.add(new StylizedPart(part));
            }
        }
        return parts;
    }

    /** Text wrapped into lines: its HTML, the lines separated by {@code <br>}, and how many lines. */
    private record Wrapped(List<DomContent> parts, int lines) {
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
        List<DomContent> html = new ArrayList<>();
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
                html.add(br());
                from = cut;
                next++;
            }
            if (from < text.length()) {
                html.add(parts.get(i).emphasized(text.substring(from)));
            }
            offset += text.length();
        }
        return new Wrapped(html, breaks.size() + 1);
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

    /**
     * A character line without its text, as the PDF prints it: with its take number in front if {@link Options#printTakeNumber()},
     * and marked {@code highlighted} if it is the character chosen in {@link Options#getCustomCharacter()}.
     */
    private PTag character(Line line) {
        boolean highlighted = options.customCharacterScript()
                && speaksCustomCharacter(line.getRichString().getRawText(), options.getCustomCharacter());
        PTag tag = p(attrs(highlighted ? ".character.highlighted" : ".character"));
        if (options.printTakeNumber()) {
            tag.with(span(String.valueOf(line.getLineTypeNumber())).withClass("take-number"));
        }
        return tag; // the text follows, wrapped (textElement)
    }

    /**
     * True if the character line ("ROBERT (V.O.)", "ALICE + BOB") contains the chosen character, compared without
     * extension and case; as in the PDF.
     */
    static boolean speaksCustomCharacter(String characterLine, String customCharacter) {
        if (characterLine == null || customCharacter == null || customCharacter.isBlank()) {
            return false;
        }
        String wanted = customCharacter.trim();
        for (String speaker : characterLine.split("\\+")) {
            int parPos = speaker.indexOf('(');
            String name = (parPos > -1 ? speaker.substring(0, parPos) : speaker).trim();
            if (name.equalsIgnoreCase(wanted)) {
                return true;
            }
        }
        return false;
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

    private static Line prevSkippingComments(Line l) {
        Line p = l.hasPrev() ? l.getPrev() : null;
        while (p != null && p.getLineType() == LineType.COMMENT) {
            p = p.hasPrev() ? p.getPrev() : null;
        }
        return p;
    }

    private static Line nextSkippingComments(Line l) {
        Line n = l.hasNext() ? l.getNext() : null;
        while (n != null && n.getLineType() == LineType.COMMENT) {
            n = n.hasNext() ? n.getNext() : null;
        }
        return n;
    }

    /**
     * The title page as screenplays have it (spec, 6.8): title, credit, author(s) and source centered from a third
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
        try (InputStream in = HtmlPrinter.class.getResourceAsStream("/at/hsol/fountainizer/printer/html/style.css")) {
            if (in == null) throw new IllegalStateException("Resource not found");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
        }
    }


}
