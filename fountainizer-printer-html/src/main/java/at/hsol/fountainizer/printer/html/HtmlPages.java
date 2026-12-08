package at.hsol.fountainizer.printer.html;

import j2html.tags.DomContent;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts the elements of a script on pages, in Java, so a browser only shows them (spec, 6.10). Before, a script in the
 * page measured every element in the browser and filled the pages; in a preview that ran on the thread that draws
 * the window, a quarter of a second for a long script.
 * <p>
 * The heights are known without a browser, because the text is set in a monospaced font at a fixed line height and
 * the lines are wrapped here ({@link #wrap}), not by the browser: 12 pt (16 px), every character 0.6 em wide, every
 * line 1.3 em high. Vertical margins of neighbours collapse to the larger one, as in CSS.
 * <p>
 * Pages are filled as before: a dialogue (character with what follows of dialogue, parenthetical and lyrics sung in
 * it) stays together, every other element is a block of its own; a block that does not fit any more starts the next
 * page. A page break (===) ends its page.
 */
final class HtmlPages {

    /** px per pt at 96 dpi. */
    static final double PX_PER_POINT = 96.0 / 72.0;
    /** The size of the text: 12 pt. */
    static final double FONT_SIZE = 12 * PX_PER_POINT;
    /** One line of text, in px (CSS {@code line-height: 1.3}). */
    static final double LINE_HEIGHT = FONT_SIZE * 1.3;
    /** One character, in px: monospaced fonts (Courier Prime, Courier New, …) are 0.6 em wide. */
    static final double CHARACTER_WIDTH = FONT_SIZE * 0.6;

    private HtmlPages() {
    }

    /** How an element joins its neighbours into a block that is not split over two pages. */
    enum Role {
        /** A character line: starts a dialogue. */
        DIALOGUE_START,
        /** Dialogue, parenthetical, lyrics sung by a character: stays with the dialogue before it. */
        IN_DIALOGUE,
        /** Anything else: a block of its own. */
        SINGLE,
        /** A page break: what follows starts a new page. Has no height. */
        PAGE_BREAK
    }

    /**
     * An element of the script as it is printed.
     *
     * @param tag          the HTML of the element
     * @param height       its height in px, without margins
     * @param marginTop    in px
     * @param marginBottom in px
     */
    record Element(DomContent tag, Role role, double height, double marginTop, double marginBottom) {
    }

    /**
     * The elements on pages of {@code available} px for content, in their order; every page a list of the HTML of
     * its elements.
     */
    static List<List<DomContent>> fill(List<Element> elements, double available) {
        List<List<Element>> blocks = blocks(elements);
        List<List<DomContent>> pages = new ArrayList<>();
        List<DomContent> page = null;
        double pageTop = 0; // where the content of the current page begins in the flow
        // the flow: all blocks one after the other, as on one endless page
        double bottom = 0; // of the element before, border box
        double marginBefore = 0; // bottom margin of the element before
        boolean first = true;
        for (List<Element> block : blocks) {
            if (block.getFirst().role() == Role.PAGE_BREAK) {
                // the marker stays at the end of its page, so an editor still finds the element of its line
                if (page == null) {
                    page = new ArrayList<>();
                    pages.add(page);
                }
                page.add(block.getFirst().tag());
                page = null;
                continue;
            }
            double blockTop = 0;
            double blockBottom = 0;
            for (int i = 0; i < block.size(); i++) {
                Element element = block.get(i);
                double top = first ? element.marginTop() : bottom + Math.max(marginBefore, element.marginTop());
                first = false;
                if (i == 0) {
                    blockTop = top - element.marginTop();
                }
                bottom = top + element.height();
                marginBefore = element.marginBottom();
                blockBottom = bottom + element.marginBottom();
            }
            if (page != null && blockBottom - pageTop > available) {
                page = null; // does not fit: the whole block goes to a new page
            }
            if (page == null) {
                page = new ArrayList<>();
                pages.add(page);
                pageTop = blockTop;
            }
            for (Element element : block) {
                page.add(element.tag());
            }
        }
        return pages;
    }

    /** Dialogues together, page breaks alone, every other element a block of its own. */
    private static List<List<Element>> blocks(List<Element> elements) {
        List<List<Element>> blocks = new ArrayList<>();
        List<Element> dialogue = null;
        for (Element element : elements) {
            if (element.role() == Role.IN_DIALOGUE && dialogue != null) {
                dialogue.add(element);
                continue;
            }
            List<Element> block = new ArrayList<>();
            block.add(element);
            blocks.add(block);
            dialogue = element.role() == Role.DIALOGUE_START ? block : null;
        }
        return blocks;
    }

    /** How many characters fit in {@code width} px. */
    static int charactersIn(double width) {
        return Math.max(1, (int) Math.floor(width / CHARACTER_WIDTH + 1e-6));
    }

    /**
     * Where {@code text} is wrapped into lines of at most {@code width} characters: the positions at which a new
     * line starts, none if it fits in one. Lines break between words; spaces at a break stay at the end of the line
     * before. A word longer than a line is cut.
     */
    static List<Integer> wrap(String text, int width) {
        List<Integer> breaks = new ArrayList<>();
        int lineStart = 0;
        int position = 0;
        int length = text.length();
        while (position < length) {
            int wordStart = position;
            while (wordStart < length && text.charAt(wordStart) == ' ') {
                wordStart++;
            }
            int wordEnd = wordStart;
            while (wordEnd < length && text.charAt(wordEnd) != ' ') {
                wordEnd++;
            }
            if (wordEnd == wordStart) {
                break; // only spaces left: they hang at the end of the line
            }
            if (wordEnd - lineStart > width && wordStart > lineStart) {
                lineStart = wordStart; // the word goes to the next line
                breaks.add(lineStart);
            }
            while (wordEnd - lineStart > width) {
                lineStart += width; // too long for a line: cut
                breaks.add(lineStart);
            }
            position = wordEnd;
        }
        return breaks;
    }
}
