package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.printer.pdf.PdfHeaderFooter;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

/**
 * The page layout the editor sets up and hands to the printers: paper, margins, the spacing of every element, the
 * places of the numbers and header and footer, with the ready-made {@link Template}s.
 *
 * @param paper          the size of the pages
 * @param margins        the margins of the page; the text column lies between them
 * @param spacings       the spacing of every element of {@link #ELEMENTS}
 * @param customSpacings the spacing of types of lines that parser extensions add, by the id of the type, where it
 *                       differs from the default of the type; see {@link #spacing(Line)}
 * @param numberPlaces   where the numbers of the elements of {@link #NUMBERED} stand ({@code Options#numbered()})
 * @param headerFooter   the bars at the top and the bottom of the pages of the script
 */
public record ScriptPageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                               Map<String, Spacing> customSpacings, Map<LineType, NumberPlace> numberPlaces,
                               HeaderFooter headerFooter) implements PageLayout {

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

    /** Margins of the page. */
    public record Margins(float top, float right, float bottom, float left) implements PageLayout.Margins {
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
    public record Spacing(float left, float right, float before, float after, Alignment alignment)
            implements PageLayout.Spacing {
        public Spacing {
            Objects.requireNonNull(alignment);
        }

        /** {@code spacing} as a value of this layout. */
        public static Spacing of(PageLayout.Spacing spacing) {
            if (spacing instanceof Spacing own) {
                return own;
            }
            return new Spacing(spacing.left(), spacing.right(), spacing.before(), spacing.after(),
                    spacing.alignment());
        }
    }

    /**
     * Where the number of an element stands.
     *
     * @param side in which margin
     * @param gap  the space between a number on the left and the text column
     */
    public record NumberPlace(NumberSide side, float gap) implements PageLayout.NumberPlace {
        public NumberPlace {
            Objects.requireNonNull(side);
        }

        /** Where the number of an element of {@code type} stands unless set: a scene's in both margins. */
        public static NumberPlace standard(LineType type) {
            return new NumberPlace(type == LineType.HEADING ? NumberSide.BOTH : NumberSide.LEFT, NUMBER_GAP);
        }
    }

    /**
     * Header and footer of the pages of the script.
     *
     * @param printed    whether the pages have header and footer
     * @param lineAbove  the width of the line above each bar; 0 for none
     * @param lineBelow  the width of the line below each bar; 0 for none
     * @param background the colour of the bars; null for none
     * @param fields     what stands in each place; a place that is missing is empty
     */
    public record HeaderFooter(boolean printed, float lineAbove, float lineBelow, Rgb background,
                               Map<Place, Field> fields) implements PageLayout.HeaderFooter {

        /** What the places hold when header and footer are first switched on: the title and the page number. */
        private static final Map<Place, Field> STANDARD_FIELDS = Map.of(Place.HEADER_LEFT, Field.TITLE,
                Place.HEADER_RIGHT, Field.PAGE_NUMBER);

        /** What is used unless set: off; once switched on, lines of 0.5 pt, no background, title and page number. */
        public static final HeaderFooter NONE = new HeaderFooter(false, 0.5F, 0.5F, null, STANDARD_FIELDS);

        public HeaderFooter {
            if (!(lineAbove >= 0) || !(lineBelow >= 0) || Float.isInfinite(lineAbove)
                    || Float.isInfinite(lineBelow)) {
                throw new IllegalArgumentException("The width of a line is 0 or more: " + lineAbove + ", "
                        + lineBelow);
            }
            EnumMap<Place, Field> copy = new EnumMap<>(Place.class);
            if (fields != null) {
                fields.forEach((place, field) -> copy.put(Objects.requireNonNull(place),
                        Objects.requireNonNull(field)));
            }
            fields = Collections.unmodifiableMap(copy);
        }

        /** {@code headerFooter} as a value of this layout. */
        public static HeaderFooter of(PageLayout.HeaderFooter headerFooter) {
            if (headerFooter instanceof HeaderFooter own) {
                return own;
            }
            return new HeaderFooter(headerFooter.printed(), headerFooter.lineAbove(), headerFooter.lineBelow(),
                    headerFooter.background(), headerFooter.fields());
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
         * The word before the page number, in the language of the editor: "Page", in German "Seite". It is not a
         * setting, so the print is always in the language the editor shows.
         */
        @Override
        public String pageWord() {
            return Messages.get(MessageKey.PAGE_HEADER_PAGE_WORD);
        }
    }

    public ScriptPageLayout {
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
    public ScriptPageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                            Map<String, Spacing> customSpacings, Map<LineType, NumberPlace> numberPlaces) {
        this(paper, margins, spacings, customSpacings, numberPlaces, HeaderFooter.NONE);
    }

    /** A layout with the numbers where they stand unless set ({@link NumberPlace#standard(LineType)}). */
    public ScriptPageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                            Map<String, Spacing> customSpacings) {
        this(paper, margins, spacings, customSpacings, Map.of());
    }

    /** A layout in which every type of line of a parser extension has the spacing it brings. */
    public ScriptPageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings) {
        this(paper, margins, spacings, Map.of());
    }

    /** The layout of {@code template} on {@code paper}. */
    public static ScriptPageLayout of(Template template, Paper paper) {
        return switch (template) {
            case FOUNTAINIZER -> fountainizer(paper);
            case HOLLYWOOD -> hollywood(paper);
        };
    }

    /** What Fountainizer printed before layouts could be chosen: Fountainizer on US Letter. */
    public static ScriptPageLayout standard() {
        return of(Template.FOUNTAINIZER, Paper.LETTER);
    }

    /** The width of {@code paper}, in points. */
    public static float width(Paper paper) {
        return switch (paper) {
            case LETTER, LEGAL -> 612;
            case A4 -> 595.28F;
            case A5 -> 419.53F;
        };
    }

    /** The height of {@code paper}, in points. */
    public static float height(Paper paper) {
        return switch (paper) {
            case LETTER -> 792;
            case A4 -> 841.89F;
            case LEGAL -> 1008;
            case A5 -> 595.28F;
        };
    }

    /**
     * The values the PDF printer has always used, as they come out on the page: transitions end 160 pt before the
     * right edge of the column, centered lines are centered on the paper (the column lies 20 pt right of its
     * middle), only the space after an element was printed.
     */
    private static ScriptPageLayout fountainizer(Paper paper) {
        Map<LineType, Spacing> spacings = new EnumMap<>(LineType.class);
        spacings.put(LineType.HEADING, new Spacing(80, 0, 0, 0, Alignment.LEFT));
        spacings.put(LineType.ACTION, new Spacing(0, 40, 0, 0, Alignment.LEFT));
        spacings.put(LineType.CHARACTER, new Spacing(0, 0, 0, 0, Alignment.LEFT));
        spacings.put(LineType.PARENTHETICAL, new Spacing(20, 0, 0, 0, Alignment.LEFT));
        spacings.put(LineType.DIALOGUE, new Spacing(40, 80, 0, 0, Alignment.LEFT));
        spacings.put(LineType.TRANSITION, new Spacing(0, 160, 0, 0, Alignment.RIGHT));
        spacings.put(LineType.CENTERED, new Spacing(0, 40, 0, 10, Alignment.CENTER));
        spacings.put(LineType.LYRICS, new Spacing(0, 40, 0, 10, Alignment.CENTER));
        return new ScriptPageLayout(paper, new Margins(60, 40, 80, 80), spacings);
    }

    private static ScriptPageLayout hollywood(Paper paper) {
        Margins margins = new Margins(INCH, INCH, INCH, 1.5F * INCH);
        float columnEnd = width(paper) - margins.right(); // from the left edge of the paper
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
        return new ScriptPageLayout(paper, margins, spacings);
    }

    @Override
    public float paperWidth() {
        return width(paper);
    }

    @Override
    public float paperHeight() {
        return height(paper);
    }

    @Override
    public Spacing spacing(LineType type) {
        return spacings.getOrDefault(type, NONE);
    }

    @Override
    public Spacing spacing(Line line) {
        Optional<CustomLineType> custom = line.getCustomType();
        if (line.getLineType() != LineType.CUSTOM || custom.isEmpty()) {
            return spacing(line.getLineType());
        }
        Spacing changed = customSpacings.get(custom.get().id());
        if (changed != null) {
            return changed;
        }
        return custom.get().spacing().map(Spacing::of).orElseGet(() -> spacing(LineType.ACTION));
    }

    /** Width of the text column: the paper less the margins left and right. */
    public float columnWidth() {
        return paperWidth() - margins.left() - margins.right();
    }

    @Override
    public NumberPlace numberPlace(LineType type) {
        return numberPlaces.getOrDefault(type, NumberPlace.standard(type));
    }

    /** Whether the header is printed and the top margin is too small for it ({@link PdfHeaderFooter#space}). */
    public boolean headerTooHigh() {
        return PdfHeaderFooter.prints(headerFooter, PdfHeaderFooter.Bar.HEADER)
                && margins.top() < PdfHeaderFooter.space(headerFooter);
    }

    /** Whether the footer is printed and the bottom margin is too small for it ({@link PdfHeaderFooter#space}). */
    public boolean footerTooHigh() {
        return PdfHeaderFooter.prints(headerFooter, PdfHeaderFooter.Bar.FOOTER)
                && margins.bottom() < PdfHeaderFooter.space(headerFooter);
    }

    public ScriptPageLayout withPaper(Paper newPaper) {
        return new ScriptPageLayout(newPaper, margins, spacings, customSpacings, numberPlaces, headerFooter);
    }

    public ScriptPageLayout withMargins(Margins newMargins) {
        return new ScriptPageLayout(paper, newMargins, spacings, customSpacings, numberPlaces, headerFooter);
    }

    public ScriptPageLayout withHeaderFooter(HeaderFooter newHeaderFooter) {
        return new ScriptPageLayout(paper, margins, spacings, customSpacings, numberPlaces,
                Objects.requireNonNull(newHeaderFooter));
    }

    /** This layout with the number of the elements of {@code type} at {@code place}; only for {@link #NUMBERED}. */
    public ScriptPageLayout withNumberPlace(LineType type, NumberPlace place) {
        if (!NUMBERED.contains(type)) {
            throw new IllegalArgumentException("No number of its own: " + type);
        }
        Map<LineType, NumberPlace> changed = new EnumMap<>(numberPlaces);
        changed.put(type, Objects.requireNonNull(place));
        return new ScriptPageLayout(paper, margins, spacings, customSpacings, changed, headerFooter);
    }

    /** This layout with {@code spacing} for the elements of {@code type}; only for {@link #ELEMENTS}. */
    public ScriptPageLayout withSpacing(LineType type, Spacing spacing) {
        if (!ELEMENTS.contains(type)) {
            throw new IllegalArgumentException("No spacing of its own: " + type);
        }
        Map<LineType, Spacing> changed = new EnumMap<>(spacings);
        changed.put(type, spacing);
        return new ScriptPageLayout(paper, margins, changed, customSpacings, numberPlaces, headerFooter);
    }

    /** This layout with {@code spacing} for the lines of the type of a parser extension with the id {@code typeId}. */
    public ScriptPageLayout withCustomSpacing(String typeId, Spacing spacing) {
        Map<String, Spacing> changed = new TreeMap<>(customSpacings);
        changed.put(Objects.requireNonNull(typeId), Objects.requireNonNull(spacing));
        return new ScriptPageLayout(paper, margins, spacings, changed, numberPlaces, headerFooter);
    }
}
