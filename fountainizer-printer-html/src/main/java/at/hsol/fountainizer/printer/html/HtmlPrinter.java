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
        String js = readJsFromResources();

        return html(
                head(
                        title(),
                        style(css),
                        style(HtmlPageLayout.css(options.pageLayout()))
                ),
                body(
                        // script.js numbers the pages unless this says false
                        div().withId("document").withClass("document")
                                .attr("data-page-numbers", options.printPageNumber()),
                        createScriptContent(result),
                        script(js)
                )
        );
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
        boolean german = Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage());
        return div(
                h1(german ? "Figuren" : "Characters").withClass("characterpage_heading"),
                table(
                        thead(tr(th("Name"), th("Takes"))),
                        tbody(each(characters, c -> tr(td(c.getDisplayName()), td(Integer.toString(c.getTakes())))))
                ).withClass("characterpage_table")
        ).withClass("characterpage");
    }

    private List<DomContent> createScript(Content content) {Line current = content.getFirst();
        List<DomContent> scripts = new ArrayList<>();

        while (current != null) {
            DomContent domLine = switch (current.getLineType()) {
                case EMPTY -> br();
                case ACTION -> withLineNr(p(attrs(".action")).with(formattedText(current)), current);
                case CHARACTER -> withLineNr(character(current), current);
                case DIALOGUE -> withLineNr(p(attrs(".dialogue")).with(formattedText(current)), current);
                case TRANSITION -> withLineNr(p(attrs(".transition")).with(formattedText(current)), current);
                case HEADING -> withLineNr(p(attrs(".heading")).with(formattedText(current)), current);
                case PARENTHETICAL -> withLineNr(p(attrs(".parenthetical")).with(formattedText(current)), current);
                case LYRICS -> withLineNr(p().with(formattedText(current)).withClass(lyricsClasses(current)), current);
                case CENTERED -> withLineNr(p(attrs(".centered")).with(formattedText(current)), current);
                // empty; script.js starts a new page after it
                case PAGEBREAK -> div().withClass("pagebreak").attr(LINE_NR_ATTRIBUTE, current.getLineNr());
                default -> null;
            };

            if (domLine != null) {
                scripts.add(domLine);
            }

            current = current.getNext();
        }

        return scripts;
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
        DomContent content = text(part.getText());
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
     * A character line, as the PDF prints it: with its take number in front if {@link Options#printTakeNumber()},
     * and marked {@code highlighted} if it is the character chosen in {@link Options#getCustomCharacter()}.
     */
    private PTag character(Line line) {
        boolean highlighted = options.customCharacterScript()
                && speaksCustomCharacter(line.getRichString().getRawText(), options.getCustomCharacter());
        PTag tag = p(attrs(highlighted ? ".character.highlighted" : ".character"));
        if (options.printTakeNumber()) {
            tag.with(span(String.valueOf(line.getLineTypeNumber())).withClass("take-number"));
        }
        return tag.with(formattedText(line));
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

    private String readJsFromResources() {
        try (InputStream in = HtmlPrinter.class.getResourceAsStream("/at/hsol/fountainizer/printer/html/script.js")) {
            if (in == null) throw new IllegalStateException("Resource not found");
            return new String(in.readAllBytes(), StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new RuntimeException(e);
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
