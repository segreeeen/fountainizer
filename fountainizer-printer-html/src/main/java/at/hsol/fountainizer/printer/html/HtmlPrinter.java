package at.hsol.fountainizer.printer.html;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Content;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.ParserResult;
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
                        style(css)
                ),
                body(
                        div().withId("document").withClass("document"),
                        createScriptContent(result),
                        script(js)
                )
        );
    }

    /**
     * Title page (if {@link Options#printTitlePage()}), character page (if {@link Options#printCharacterPage()} and
     * the script has characters) and the script. Same order as in the PDF.
     */
    private DomContent createScriptContent(ParserResult result) {
        Content content = result.content();
        List<? extends CharacterInfo> characters = result.metaData() == null ? List.of()
                : result.metaData().getCharacters();
        return div(
                iff(options.printTitlePage(), div(
                        createTitlePage(content.getTitlepageLines())
                ).withClass("titlepage")),
                iff(options.printCharacterPage() && !characters.isEmpty(), div(
                        createCharacterPage(characters)
                ).withClass("characterpage")),
                each(createScript(content), s -> s)
        ).withId("script-content");
    }

    /** Character index as in the PDF: every character as written in the script and its number of takes. */
    static DomContent createCharacterPage(List<? extends CharacterInfo> characters) {
        return div(
                h1("Character Index").withClass("characterpage_heading"),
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
                case ACTION -> withLineNr(p(attrs(".action"), current.getText()), current);
                case CHARACTER -> withLineNr(p(attrs(".character"), current.getText()), current);
                case DIALOGUE -> withLineNr(p(attrs(".dialogue"), current.getText()), current);
                case TRANSITION -> withLineNr(p(attrs(".transition"), current.getText()), current);
                case HEADING -> withLineNr(p(attrs(".heading"), current.getText()), current);
                case PARENTHETICAL -> withLineNr(p(attrs(".parenthetical"), current.getText()), current);
                case LYRICS -> withLineNr(p(current.getText()).withClass(lyricsClasses(current)), current);
                case CENTERED -> withLineNr(p(attrs(".centered"), current.getText()), current);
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
     * Name of the attribute that holds the line of the original text ({@link Line#getLineNr()}, counted from 0).
     * An editor can use it to find the element of a source line, e.g. to scroll a preview to the cursor.
     */
    static final String LINE_NR_ATTRIBUTE = "data-line";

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

    private DomContent createTitlePage(Map<LineType, List<Line>> titlepageLines) {
        List<Line> titleLines = titlepageLines.get(LineType.TITLEPAGE_TITLE);
        List<Line> titleLinesCenter = titlepageLines.get(LineType.TITLEPAGE_CENTERED);
        List<Line> titleLinesLeft = titlepageLines.get(LineType.TITLEPAGE_LEFT);
        List<Line> titleLinesRight = titlepageLines.get(LineType.TITLEPAGE_RIGHT);

        DivTag titlePageCreator = div(attrs(".titlepage"));

        if (titleLines != null)
            titlePageCreator.with(each(titleLines, l -> withLineNr(p(attrs("p.titlepage_title"), l.getText()), l)));

        if (titleLinesCenter != null)
            titlePageCreator.with(each(titleLinesCenter, l -> withLineNr(p(attrs("p.titlepage_center"), l.getText()), l)));

        if (titleLinesLeft != null)
            titlePageCreator.with(each(titleLinesLeft, l -> withLineNr(p(attrs("p.titlepage_left"), l.getText()), l)));

        if (titleLinesRight != null)
            titlePageCreator.with(each(titleLinesRight, l -> withLineNr(p(attrs("p.titlepage_right"), l.getText()), l)));

        return titlePageCreator;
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
