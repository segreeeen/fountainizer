package at.felixb.fountainizer.core.api.types;

import at.felixb.fountainizer.core.api.parser.Line;

import java.util.Map;

/**
 * How the pages of a printed script look: the paper, the margins of the page and the spacing of every element of
 * the script. All lengths are in points (1/72 inch).
 * <p>
 * The spacing of an element is measured from the text column, the paper less the margins: an indent left and right,
 * space before and after, and where its lines stand between the indents. Font (Courier Prime, 12 pt) and line
 * height are fixed. The title page and added pages follow paper and margins.
 */
public interface PageLayout {

    /** The name of the size of the pages. */
    enum Paper {
        LETTER,
        A4,
        LEGAL,
        A5
    }

    /** Where the lines of an element stand between its indents. */
    enum Alignment {
        LEFT, CENTER, RIGHT
    }

    /** In which margin of the page the number of an element stands. */
    enum NumberSide {
        LEFT, RIGHT, BOTH
    }

    /** Margins of the page. */
    interface Margins {
        float top();

        float right();

        float bottom();

        float left();
    }

    /** The spacing of an element of the script. */
    interface Spacing {
        /** Indent from the left edge of the text column. */
        float left();

        /** Indent from the right edge of the text column. */
        float right();

        /** Space before the element, besides the empty lines of the script. */
        float before();

        /** Space after the element. */
        float after();

        /** Where its lines stand between the indents. */
        Alignment alignment();
    }

    /**
     * Where the number of an element stands: in the margin left of the text column, right of it, or in both. On the
     * left it ends {@link #gap()} before the column; on the right it stands as the mirror image of that, beginning as
     * far from the right edge of the paper as a number on the left ends from the left edge.
     */
    interface NumberPlace {
        /** In which margin. */
        NumberSide side();

        /** The space between a number on the left and the text column. */
        float gap();
    }

    /**
     * The header and the footer of the pages of the script, not of the title page and added pages: a bar in
     * the top margin and one in the bottom margin, each with three places, at the left, in the middle and at the right
     * ({@link Place}). A place holds an entry of the title page, the name of the file or the page number
     * ({@link Field}), or nothing; what a script does not have leaves its place empty. A bar is printed only if one
     * of its places holds something. Lines and background are the same for both bars.
     */
    interface HeaderFooter {

        /** A place in a bar: the bar and the column (left, middle, right). */
        enum Place {
            HEADER_LEFT, HEADER_CENTER, HEADER_RIGHT, FOOTER_LEFT, FOOTER_CENTER, FOOTER_RIGHT
        }

        /** What a place can hold. */
        enum Field {
            /** The title of the title page, its lines joined by a space; without a title the name of the file. */
            TITLE,
            /** The author or authors ({@code Author:} or {@code Authors:}), several lines joined by a comma. */
            AUTHOR,
            /** {@code Source:} of the title page. */
            SOURCE,
            /** {@code Draft date:} or {@code Date:} of the title page. */
            DRAFT_DATE,
            /** {@code Revision:} of the title page, which the title page does not print. */
            REVISION,
            /** {@code Copyright:} of the title page. */
            COPYRIGHT,
            /** The name of the file of the script without its extension ({@code Options#scriptName()}). */
            FILE_NAME,
            /** The number of the page; empty if the pages are not numbered. */
            PAGE_NUMBER
        }

        /** Whether the pages have header and footer. */
        boolean printed();

        /** The width of the line above each bar; 0 for none. */
        float lineAbove();

        /** The width of the line below each bar; 0 for none. */
        float lineBelow();

        /** The colour of the bars; null for none. */
        Rgb background();

        /** What stands in each place; a place that is missing is empty. */
        Map<Place, Field> fields();

        /**
         * The word before the page number in a bar, such as "Page" or "Seite"; the printer puts a space and the number
         * after it.
         */
        String pageWord();
    }

    /** The size of the pages. */
    Paper paper();

    /** The width of the pages. */
    float paperWidth();

    /** The height of the pages. */
    float paperHeight();

    /** The margins of the page; the text column lies between them. */
    Margins margins();

    /** The spacing of an element; no indents and no space for a line that has no spacing of its own. */
    Spacing spacing(LineType type);

    /**
     * The spacing of {@code line}. For a line of a type of a parser extension: the spacing this layout has for that
     * type, else the default of the type, else the spacing of action. For every other line: the spacing of its type,
     * as {@link #spacing(LineType)}.
     */
    Spacing spacing(Line line);

    /** Where the number of an element of {@code type} stands. */
    NumberPlace numberPlace(LineType type);

    /** The bars at the top and the bottom of the pages of the script. */
    HeaderFooter headerFooter();
}
