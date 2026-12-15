package at.felixb.fountainizer.core.api.types;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * How the pages of a printed script look: the paper, the margins of the page and the spacing of every element of
 * the script. All lengths are in points (1/72 inch).
 * <p>
 * The spacing of an element is measured from the text column, the paper less the margins: an indent left and right,
 * space before and after, and where its lines stand between the indents. Font (Courier Prime, 12 pt) and line
 * height are fixed. Title page and character page follow paper and margins.
 *
 * @param paper    the size of the pages
 * @param margins  the margins of the page; the text column lies between them
 * @param spacings the spacing of every element of {@link #ELEMENTS}
 * @param customSpacings the spacing of types of lines that parser extensions add, by the id of the type, where it
 *                       differs from the default of the type; see {@link #spacing(Line)}
 * @param numberPlaces   where the numbers of the elements of {@link #NUMBERED} stand ({@code Options#numbered()})
 * @param headerFooter   the bars at the top and the bottom of the pages of the script; see {@link HeaderFooter}
 */
public record PageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                         Map<String, Spacing> customSpacings, Map<LineType, NumberPlace> numberPlaces,
                         HeaderFooter headerFooter) {

    /** The elements of the script that have a spacing of their own. */
    public static final Set<LineType> ELEMENTS = Collections.unmodifiableSet(EnumSet.of(LineType.HEADING,
            LineType.ACTION, LineType.CHARACTER, LineType.PARENTHETICAL, LineType.DIALOGUE, LineType.TRANSITION,
            LineType.CENTERED, LineType.LYRICS));

    /** The elements of the script that can be printed with a number beside them; for characters, the take. */
    public static final Set<LineType> NUMBERED = Collections.unmodifiableSet(EnumSet.of(LineType.HEADING,
            LineType.ACTION, LineType.CHARACTER, LineType.TRANSITION, LineType.CENTERED, LineType.LYRICS));

    private static final float INCH = 72;
    /** How far a number stands from the text column unless set: a third of an inch. */
    private static final float NUMBER_GAP = 24;
    private static final Spacing NONE = new Spacing(0, 0, 0, 0, Alignment.LEFT);

    /** Paper sizes, in points. */
    public enum Paper {
        LETTER(612, 792),
        A4(595.28F, 841.89F),
        LEGAL(612, 1008),
        A5(419.53F, 595.28F);

        private final float width;
        private final float height;

        Paper(float width, float height) {
            this.width = width;
            this.height = height;
        }

        public float width() {
            return width;
        }

        public float height() {
            return height;
        }
    }

    /** Where the lines of an element stand between its indents. */
    public enum Alignment {
        LEFT, CENTER, RIGHT
    }

    /** Ready-made layouts, for any paper. */
    public enum Template {
        /**
         * The layout Fountainizer has always printed: narrow margins, characters at the left of the column,
         * dialogue indented a little.
         */
        FOUNTAINIZER,
        /**
         * The US screenplay format, the usual one in the industry (not a norm): margins of 1" (1.5" on the left),
         * characters at 3.7", parentheticals from 3.1" to 5.4", dialogue from 2.5" to 6", transitions at the right,
         * each from the left edge of the paper. On other paper the elements stand at the same place from the left.
         */
        HOLLYWOOD
    }

    /** In which margin of the page the number of an element stands. */
    public enum NumberSide {
        LEFT, RIGHT, BOTH
    }

    /**
     * Where the number of an element stands: in the margin left of the text column, right of it, or in both. On the
     * left it ends {@code gap} before the column; on the right it stands as the mirror image of that, beginning as far
     * from the right edge of the paper as a number on the left ends from the left edge.
     *
     * @param side in which margin
     * @param gap  the space between a number on the left and the text column
     */
    public record NumberPlace(NumberSide side, float gap) {
        public NumberPlace {
            Objects.requireNonNull(side);
        }

        /** Where the number of an element of {@code type} stands unless set: a scene's in both margins. */
        public static NumberPlace standard(LineType type) {
            return new NumberPlace(type == LineType.HEADING ? NumberSide.BOTH : NumberSide.LEFT, NUMBER_GAP);
        }
    }

    /**
     * The header and the footer of the pages of the script, not of the title page and the character page: a bar in
     * the top margin and one in the bottom margin, each with three places, at the left, in the middle and at the right
     * ({@link Place}). A place holds an entry of the title page, the name of the file or the page number
     * ({@link Field}), or nothing; what a script does not have leaves its place empty. A bar is printed only if one
     * of its places holds something.
     * <p>
     * Each bar is {@link #HEIGHT} high and as wide as the text column, {@link #GAP} away from it: the header above,
     * the footer below, so they take no room from the text; {@link #space()} is how much of the margin each needs.
     * Lines and background are the same for both. The lines are black and lie outside a bar, one on its top edge and
     * one on its bottom edge. The texts are in Courier Prime, 12 pt, like the script. The page number below the text,
     * which the pages have without this, is left out where a bar holds the page number or the footer is printed
     * ({@link #replacesPageNumber()}).
     *
     * @param printed    whether the pages have header and footer
     * @param lineAbove  the width of the line above each bar; 0 for none
     * @param lineBelow  the width of the line below each bar; 0 for none
     * @param background the colour of the bars; null for none
     * @param fields     what stands in each place; a place that is missing is empty
     */
    public record HeaderFooter(boolean printed, float lineAbove, float lineBelow, Rgb background,
                               Map<Place, Field> fields) {

        /** The height of the text of a bar. */
        public static final float TEXT_HEIGHT = 12;
        /** The space above and below the text in a bar. */
        public static final float INSET = 4;
        /** The height of a bar, without its lines. */
        public static final float HEIGHT = TEXT_HEIGHT + 2 * INSET;
        /** The space between a bar and the text column. */
        public static final float GAP = 12;
        /** How far the texts at the left and the right stand in from the ends of a bar. */
        public static final float PADDING = 6;
        /** The width of a character of the texts: Courier Prime, 12 pt, has the same width for every one. */
        public static final float CHARACTER_WIDTH = 7.2F;
        /** The least number of characters between two texts of a bar. */
        private static final int TEXT_GAP = 2;
        private static final String ELLIPSIS = "…";
        /** What the places hold when header and footer are first switched on: the title and the page number. */
        private static final Map<Place, Field> STANDARD_FIELDS = Map.of(Place.HEADER_LEFT, Field.TITLE,
                Place.HEADER_RIGHT, Field.PAGE_NUMBER);
        /** What is used unless set: off; once switched on, lines of 0.5 pt, no background, title and page number. */
        public static final HeaderFooter NONE = new HeaderFooter(false, 0.5F, 0.5F, null, STANDARD_FIELDS);

        /** The bar at the top of a page or the one at the bottom. */
        public enum Bar {
            HEADER, FOOTER
        }

        /** A place in a bar: the bar and the column (left, middle, right). */
        public enum Place {
            HEADER_LEFT, HEADER_CENTER, HEADER_RIGHT, FOOTER_LEFT, FOOTER_CENTER, FOOTER_RIGHT;

            public Bar bar() {
                return ordinal() < 3 ? Bar.HEADER : Bar.FOOTER;
            }

            /** 0 for the left, 1 for the middle, 2 for the right. */
            public int column() {
                return ordinal() % 3;
            }
        }

        /** What a place can hold. */
        public enum Field {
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
            /** "Page 12", in German "Seite 12"; empty if the pages are not numbered. Never shortened. */
            PAGE_NUMBER
        }

        /** The texts of a bar, shortened so that they fit next to each other; empty where none. */
        public record Row(String left, String center, String right) {
        }

        public HeaderFooter {
            if (!(lineAbove >= 0) || !(lineBelow >= 0) || Float.isInfinite(lineAbove)
                    || Float.isInfinite(lineBelow)) {
                throw new IllegalArgumentException("The width of a line is 0 or more: " + lineAbove + ", "
                        + lineBelow);
            }
            EnumMap<Place, Field> copy = new EnumMap<>(Place.class);
            if (fields != null) {
                fields.forEach((place, field) -> copy.put(Objects.requireNonNull(place), Objects.requireNonNull(field)));
            }
            fields = Collections.unmodifiableMap(copy);
        }

        /** Whether {@code bar} is printed: header and footer are on and one of its places holds something. */
        public boolean prints(Bar bar) {
            return printed && fields.keySet().stream().anyMatch(place -> place.bar() == bar);
        }

        /**
         * Whether the page number below the text is left out: header and footer are on, and a place holds the page
         * number or the footer is printed, which stands where that page number would be.
         */
        public boolean replacesPageNumber() {
            return printed && (fields.containsValue(Field.PAGE_NUMBER) || prints(Bar.FOOTER));
        }

        /** How much of its margin a bar needs: the bar, its lines and the space to the text column. */
        public float space() {
            return lineAbove + HEIGHT + lineBelow + GAP;
        }

        /** These header and footer switched on or off; everything else stays. */
        public HeaderFooter withPrinted(boolean newPrinted) {
            return new HeaderFooter(newPrinted, lineAbove, lineBelow, background, fields);
        }

        /** These header and footer with {@code newFields} in their places; everything else stays. */
        public HeaderFooter withFields(Map<Place, Field> newFields) {
            return new HeaderFooter(printed, lineAbove, lineBelow, background, newFields);
        }

        /**
         * The texts of {@code bar} on page {@code page} of the script, shortened to {@code width}, the width of the
         * bar. The texts at the left and the right get their room first, the one in the middle stays centered and
         * gets what is left between them; a text that does not fit is cut and ends with "…", the page number never.
         *
         * @param content    the script, for the entries of its title page
         * @param scriptName the name of its file without the extension; null if there is none
         * @param page       the number of the page among the pages of the script, from 1
         * @param numbered   whether the pages are numbered ({@code Options#printPageNumber()})
         */
        public Row row(Bar bar, Content content, String scriptName, int page, boolean numbered, float width) {
            int characters = Math.max(0, (int) Math.floor((width - 2 * PADDING) / CHARACTER_WIDTH + 1e-4));
            String[] texts = new String[3];
            boolean[] fixed = new boolean[3];
            fields.forEach((place, field) -> {
                if (place.bar() == bar) {
                    texts[place.column()] = text(field, content, scriptName, page, numbered);
                    fixed[place.column()] = field == Field.PAGE_NUMBER;
                }
            });
            return fit(texts, fixed, characters);
        }

        /** What {@code field} holds for this script and page; empty if the script does not have it. */
        static String text(Field field, Content content, String scriptName, int page, boolean numbered) {
            String fileName = scriptName == null ? "" : scriptName.strip();
            return switch (field) {
                case TITLE -> {
                    String title = entry(content, " ", "title");
                    yield title.isEmpty() ? fileName : title;
                }
                case AUTHOR -> entry(content, ", ", "author", "authors");
                case SOURCE -> entry(content, " ", "source");
                case DRAFT_DATE -> entry(content, " ", "draft date", "date");
                case REVISION -> entry(content, " ", "revision");
                case COPYRIGHT -> entry(content, " ", "copyright");
                case FILE_NAME -> fileName;
                case PAGE_NUMBER -> numbered ? pageLabel(page) : "";
            };
        }

        /** The page number in a bar, in the language of the system: "Page 12", in German "Seite 12". */
        public static String pageLabel(int page) {
            return (CharacterPageDetail.german() ? "Seite " : "Page ") + page;
        }

        /**
         * The value of the first of {@code keys} the title page has, its lines joined by {@code separator}, without
         * markup and notes; empty if it has none of them.
         */
        private static String entry(Content content, String separator, String... keys) {
            Map<String, List<Line>> fields = content == null ? Map.of() : content.getTitlePageFields();
            for (String key : keys) {
                List<Line> lines = fields.get(key);
                if (lines != null) {
                    String value = lines.stream().map(HeaderFooter::plainText).map(String::strip)
                            .filter(text -> !text.isEmpty()).collect(Collectors.joining(separator));
                    if (!value.isEmpty()) {
                        return value;
                    }
                }
            }
            return "";
        }

        private static String plainText(Line line) {
            if (line.getRichString() == null) {
                return Objects.requireNonNullElse(line.getText(), "");
            }
            return line.getRichString().getStylizedTextParts().stream().filter(part -> !part.isComment())
                    .map(StylizedTextPart::getText).collect(Collectors.joining());
        }

        /**
         * The texts of a bar (left, center, right; null for none) cut so that they fit into {@code characters}
         * characters with at least {@link #TEXT_GAP} between them. A fixed text is never cut.
         */
        static Row fit(String[] texts, boolean[] fixed, int characters) {
            String left = Objects.requireNonNullElse(texts[0], "");
            String center = Objects.requireNonNullElse(texts[1], "");
            String right = Objects.requireNonNullElse(texts[2], "");
            if (!center.isEmpty() && !fixed[1]) {
                // the middle gets what the sides leave, as far from both as it is centered
                int side = Math.max(left.length(), right.length());
                center = cut(center, characters - 2 * (side + TEXT_GAP));
            }
            if (center.isEmpty()) {
                int room = characters - TEXT_GAP;
                if (left.length() + right.length() > room) {
                    if (fixed[0] || fixed[2]) {
                        left = fixed[0] ? left : cut(left, room - right.length());
                        right = fixed[2] ? right : cut(right, room - left.length());
                    } else if (left.length() > room / 2 && right.length() > room - room / 2) {
                        left = cut(left, room / 2);
                        right = cut(right, room - room / 2);
                    } else if (left.length() > right.length()) {
                        left = cut(left, room - right.length());
                    } else {
                        right = cut(right, room - left.length());
                    }
                }
            } else {
                // each side ends before the middle, which stays centered
                int side = (characters - center.length()) / 2 - TEXT_GAP;
                left = fixed[0] ? left : cut(left, side);
                right = fixed[2] ? right : cut(right, side);
            }
            return new Row(left, center, right);
        }

        /** {@code text} if it has at most {@code characters} characters, else cut to them and ending with "…". */
        private static String cut(String text, int characters) {
            if (text.length() <= characters) {
                return text;
            }
            if (characters < 2) {
                return "";
            }
            return text.substring(0, characters - 1).stripTrailing() + ELLIPSIS;
        }
    }

    /** Margins of the page. */
    public record Margins(float top, float right, float bottom, float left) {
    }

    /**
     * The spacing of an element of the script.
     *
     * @param left      indent from the left edge of the text column
     * @param right     indent from the right edge of the text column
     * @param before    space before the element, besides the empty lines of the script
     * @param after     space after it
     * @param alignment where its lines stand between the indents
     */
    public record Spacing(float left, float right, float before, float after, Alignment alignment) {
        public Spacing {
            Objects.requireNonNull(alignment);
        }
    }

    public PageLayout {
        Objects.requireNonNull(paper);
        Objects.requireNonNull(margins);
        EnumMap<LineType, Spacing> copy = new EnumMap<>(LineType.class);
        for (LineType type : ELEMENTS) {
            copy.put(type, Objects.requireNonNullElse(spacings.get(type), NONE));
        }
        spacings = Collections.unmodifiableMap(copy);
        customSpacings = Collections.unmodifiableMap(new TreeMap<>(customSpacings));
        EnumMap<LineType, NumberPlace> places = new EnumMap<>(LineType.class);
        for (LineType type : NUMBERED) {
            places.put(type, Objects.requireNonNullElse(numberPlaces.get(type), NumberPlace.standard(type)));
        }
        numberPlaces = Collections.unmodifiableMap(places);
        headerFooter = Objects.requireNonNullElse(headerFooter, HeaderFooter.NONE);
    }

    /** A layout without header and footer ({@link HeaderFooter#NONE}). */
    public PageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                      Map<String, Spacing> customSpacings, Map<LineType, NumberPlace> numberPlaces) {
        this(paper, margins, spacings, customSpacings, numberPlaces, HeaderFooter.NONE);
    }

    /** A layout with the numbers where they stand unless set ({@link NumberPlace#standard(LineType)}). */
    public PageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                      Map<String, Spacing> customSpacings) {
        this(paper, margins, spacings, customSpacings, Map.of());
    }

    /** A layout in which every type of line of a parser extension has the spacing it brings. */
    public PageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings) {
        this(paper, margins, spacings, Map.of());
    }

    /** The layout of {@code template} on {@code paper}. */
    public static PageLayout of(Template template, Paper paper) {
        return switch (template) {
            case FOUNTAINIZER -> fountainizer(paper);
            case HOLLYWOOD -> hollywood(paper);
        };
    }

    /** What Fountainizer printed before layouts could be chosen: Fountainizer on US Letter. */
    public static PageLayout standard() {
        return of(Template.FOUNTAINIZER, Paper.LETTER);
    }

    /**
     * The values the PDF printer has always used, as they come out on the page: transitions end 160 pt before the
     * right edge of the column, centered lines are centered on the paper (the column lies 20 pt right of its
     * middle), only the space after an element was printed.
     */
    private static PageLayout fountainizer(Paper paper) {
        Map<LineType, Spacing> spacings = new EnumMap<>(LineType.class);
        spacings.put(LineType.HEADING, new Spacing(80, 0, 0, 0, Alignment.LEFT));
        spacings.put(LineType.ACTION, new Spacing(0, 40, 0, 0, Alignment.LEFT));
        spacings.put(LineType.CHARACTER, new Spacing(0, 0, 0, 0, Alignment.LEFT));
        spacings.put(LineType.PARENTHETICAL, new Spacing(20, 0, 0, 0, Alignment.LEFT));
        spacings.put(LineType.DIALOGUE, new Spacing(40, 80, 0, 0, Alignment.LEFT));
        spacings.put(LineType.TRANSITION, new Spacing(0, 160, 0, 0, Alignment.RIGHT));
        spacings.put(LineType.CENTERED, new Spacing(0, 40, 0, 10, Alignment.CENTER));
        spacings.put(LineType.LYRICS, new Spacing(0, 40, 0, 10, Alignment.CENTER));
        return new PageLayout(paper, new Margins(60, 40, 80, 80), spacings);
    }

    private static PageLayout hollywood(Paper paper) {
        Margins margins = new Margins(INCH, INCH, INCH, 1.5F * INCH);
        float columnEnd = paper.width() - margins.right(); // from the left edge of the paper
        Map<LineType, Spacing> spacings = new EnumMap<>(LineType.class);
        spacings.put(LineType.HEADING, NONE);
        spacings.put(LineType.ACTION, NONE);
        spacings.put(LineType.CHARACTER, new Spacing(3.7F * INCH - margins.left(), 0, 0, 0, Alignment.LEFT));
        // on paper narrower than Letter (A5) the column may end before 5.4" or 6": then there
        spacings.put(LineType.PARENTHETICAL, new Spacing(3.1F * INCH - margins.left(),
                Math.max(0, columnEnd - 5.4F * INCH), 0, 0, Alignment.LEFT));
        spacings.put(LineType.DIALOGUE, new Spacing(2.5F * INCH - margins.left(),
                Math.max(0, columnEnd - 6 * INCH), 0, 0, Alignment.LEFT));
        spacings.put(LineType.TRANSITION, new Spacing(0, 0, 0, 0, Alignment.RIGHT));
        spacings.put(LineType.CENTERED, new Spacing(0, 0, 0, 0, Alignment.CENTER));
        spacings.put(LineType.LYRICS, new Spacing(0, 0, 0, 0, Alignment.CENTER));
        return new PageLayout(paper, margins, spacings);
    }

    /** The spacing of an element; none for a line that is not one of {@link #ELEMENTS}. */
    public Spacing spacing(LineType type) {
        return spacings.getOrDefault(type, NONE);
    }

    /**
     * The spacing of {@code line}. For a line of a type of a parser extension: the spacing this layout has for that
     * type, else the default of the type, else the spacing of action. For every other line: the spacing of its type,
     * as {@link #spacing(LineType)}.
     */
    public Spacing spacing(Line line) {
        Optional<CustomLineType> custom = line.getCustomType();
        if (line.getLineType() != LineType.CUSTOM || custom.isEmpty()) {
            return spacing(line.getLineType());
        }
        Spacing changed = customSpacings.get(custom.get().id());
        if (changed != null) {
            return changed;
        }
        return custom.get().spacing().orElseGet(() -> spacing(LineType.ACTION));
    }

    /** Width of the text column: the paper less the margins left and right. */
    public float columnWidth() {
        return paper.width() - margins.left() - margins.right();
    }

    /** Where the number of an element of {@code type} stands; for others than {@link #NUMBERED} the standard. */
    public NumberPlace numberPlace(LineType type) {
        return numberPlaces.getOrDefault(type, NumberPlace.standard(type));
    }

    /** Whether the header is printed and the top margin is too small for it ({@link HeaderFooter#space()}). */
    public boolean headerTooHigh() {
        return headerFooter.prints(HeaderFooter.Bar.HEADER) && margins.top() < headerFooter.space();
    }

    /** Whether the footer is printed and the bottom margin is too small for it ({@link HeaderFooter#space()}). */
    public boolean footerTooHigh() {
        return headerFooter.prints(HeaderFooter.Bar.FOOTER) && margins.bottom() < headerFooter.space();
    }

    public PageLayout withPaper(Paper newPaper) {
        return new PageLayout(newPaper, margins, spacings, customSpacings, numberPlaces, headerFooter);
    }

    public PageLayout withMargins(Margins newMargins) {
        return new PageLayout(paper, newMargins, spacings, customSpacings, numberPlaces, headerFooter);
    }

    public PageLayout withHeaderFooter(HeaderFooter newHeaderFooter) {
        return new PageLayout(paper, margins, spacings, customSpacings, numberPlaces,
                Objects.requireNonNull(newHeaderFooter));
    }

    public PageLayout withNumberPlace(LineType type, NumberPlace place) {
        if (!NUMBERED.contains(type)) {
            throw new IllegalArgumentException("No number of its own: " + type);
        }
        Map<LineType, NumberPlace> changed = new EnumMap<>(numberPlaces);
        changed.put(type, Objects.requireNonNull(place));
        return new PageLayout(paper, margins, spacings, customSpacings, changed, headerFooter);
    }

    public PageLayout withSpacing(LineType type, Spacing spacing) {
        if (!ELEMENTS.contains(type)) {
            throw new IllegalArgumentException("No spacing of its own: " + type);
        }
        Map<LineType, Spacing> changed = new EnumMap<>(spacings);
        changed.put(type, spacing);
        return new PageLayout(paper, margins, changed, customSpacings, numberPlaces, headerFooter);
    }

    /** This layout with {@code spacing} for the lines of the type of a parser extension with the id {@code typeId}. */
    public PageLayout withCustomSpacing(String typeId, Spacing spacing) {
        Map<String, Spacing> changed = new TreeMap<>(customSpacings);
        changed.put(Objects.requireNonNull(typeId), Objects.requireNonNull(spacing));
        return new PageLayout(paper, margins, spacings, changed, numberPlaces, headerFooter);
    }
}
