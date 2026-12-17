package at.felixb.fountainizer.printer.html;

import j2html.tags.DomContent;

import java.util.ArrayList;
import java.util.List;

/**
 * Puts the elements of a script on pages, in Java, so a browser only shows them. Before, a script in the
 * page measured every element in the browser and filled the pages; in a preview that ran on the thread that draws
 * the window, a quarter of a second for a long script.
 * <p>
 * The heights are known without a browser, because the text is set in a monospaced font at a fixed line height and
 * the lines are wrapped here ({@link #wrap}), not by the browser: 12 pt (16 px), every character 0.6 em wide, every
 * line 1.3 em high. Vertical margins of neighbours collapse to the larger one, as in CSS.
 * <p>
 * Pages are filled as before: a dialogue (character with what follows of dialogue, parenthetical and lyrics sung in
 * it) stays together, every other element is a block of its own; a block that does not fit any more starts the next
 * page. A block higher than a whole page starts where it is and goes on on the next pages, broken between two lines,
 * also within a paragraph, as in the PDF. A page break (===) ends its page.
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
    /** Heights within this many px count as equal: positions add up lines of a fraction of a px. */
    private static final double EPSILON = 1e-6;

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

    /** Makes the HTML of some of the lines of an element, so it can be split over two pages. */
    @FunctionalInterface
    interface Part {
        /**
         * The HTML of the lines {@code from} (inclusive) to {@code to} (exclusive), counted from 0. A part that does
         * not begin with the first line has no top margin.
         */
        DomContent lines(int from, int to);
    }

    /**
     * An element of the script as it is printed.
     *
     * @param tag          the HTML of the element
     * @param height       its height in px, without margins
     * @param marginTop    in px
     * @param marginBottom in px
     * @param part         makes the HTML of some of its lines, each {@link #LINE_HEIGHT} high; null for an element
     *                     that is never split
     */
    record Element(DomContent tag, Role role, double height, double marginTop, double marginBottom, Part part) {

        /** An element that is never split. */
        Element(DomContent tag, Role role, double height, double marginTop, double marginBottom) {
            this(tag, role, height, marginTop, marginBottom, null);
        }

        /** How many lines it has, if it can be split. */
        int lines() {
            return (int) Math.round(height / LINE_HEIGHT);
        }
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
            if (blockBottom - blockTop > available + EPSILON) {
                // higher than a page: it starts here and is broken where a page is full
                PageAt at = placeSplit(block, pages, page, pageTop, blockTop, available);
                page = at.page();
                pageTop = at.pageTop();
                bottom = at.bottom();
                continue;
            }
            if (page != null && blockBottom - pageTop > available + EPSILON) {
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

    /**
     * Where the filling of pages stands: the current page, where its content begins in the flow, and the bottom of
     * the element placed last.
     */
    private record PageAt(List<DomContent> page, double pageTop, double bottom) {
    }

    /**
     * Places a block higher than a page element by element, from the current page {@code page} on (none: a new page).
     * An element that does not fit any more is split after the last line that still fits, if it can be split; else
     * it goes to the next page as a whole. The positions are those of the flow, as in {@link #fill}.
     */
    private static PageAt placeSplit(List<Element> block, List<List<DomContent>> pages, List<DomContent> page,
                                     double pageTop, double blockTop, double available) {
        if (page == null) {
            page = new ArrayList<>();
            pages.add(page);
            pageTop = blockTop;
        }
        double bottom = blockTop;
        double marginBefore = 0;
        for (int i = 0; i < block.size(); i++) {
            Element element = block.get(i);
            double top = i == 0 ? blockTop + element.marginTop()
                    : bottom + Math.max(marginBefore, element.marginTop());
            marginBefore = element.marginBottom();
            if (top + element.height() - pageTop <= available + EPSILON) {
                page.add(element.tag());
                bottom = top + element.height();
                continue;
            }
            int lines = element.part() == null ? 0 : element.lines();
            int from = 0;
            int fit = lines == 0 ? 0 : (int) Math.floor((pageTop + available - top + EPSILON) / LINE_HEIGHT);
            if (fit >= 1) {
                page.add(element.part().lines(0, fit));
                from = fit;
                top += fit * LINE_HEIGHT;
                pageTop = top; // the rest has no top margin
                page = new ArrayList<>();
                pages.add(page);
            } else if (!page.isEmpty()) {
                pageTop = top - element.marginTop();
                page = new ArrayList<>();
                pages.add(page);
            }
            // the rest, broken where a page is full; an element that cannot be split goes on one page as a whole
            while (lines > 0 && (lines - from) * LINE_HEIGHT > pageTop + available - top + EPSILON) {
                int onPage = Math.max(1, (int) Math.floor((pageTop + available - top + EPSILON) / LINE_HEIGHT));
                page.add(element.part().lines(from, from + onPage));
                from += onPage;
                top += onPage * LINE_HEIGHT;
                pageTop = top;
                page = new ArrayList<>();
                pages.add(page);
            }
            page.add(from == 0 ? element.tag() : element.part().lines(from, lines));
            bottom = top + (from == 0 ? element.height() : (lines - from) * LINE_HEIGHT);
        }
        return new PageAt(page, pageTop, bottom);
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
