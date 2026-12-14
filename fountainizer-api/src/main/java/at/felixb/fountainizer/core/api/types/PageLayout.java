package at.felixb.fountainizer.core.api.types;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;

import java.util.Collections;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.TreeMap;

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
 */
public record PageLayout(Paper paper, Margins margins, Map<LineType, Spacing> spacings,
                         Map<String, Spacing> customSpacings, Map<LineType, NumberPlace> numberPlaces) {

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

    public PageLayout withPaper(Paper newPaper) {
        return new PageLayout(newPaper, margins, spacings, customSpacings, numberPlaces);
    }

    public PageLayout withMargins(Margins newMargins) {
        return new PageLayout(paper, newMargins, spacings, customSpacings, numberPlaces);
    }

    public PageLayout withNumberPlace(LineType type, NumberPlace place) {
        if (!NUMBERED.contains(type)) {
            throw new IllegalArgumentException("No number of its own: " + type);
        }
        Map<LineType, NumberPlace> changed = new EnumMap<>(numberPlaces);
        changed.put(type, Objects.requireNonNull(place));
        return new PageLayout(paper, margins, spacings, customSpacings, changed);
    }

    public PageLayout withSpacing(LineType type, Spacing spacing) {
        if (!ELEMENTS.contains(type)) {
            throw new IllegalArgumentException("No spacing of its own: " + type);
        }
        Map<LineType, Spacing> changed = new EnumMap<>(spacings);
        changed.put(type, spacing);
        return new PageLayout(paper, margins, changed, customSpacings, numberPlaces);
    }

    /** This layout with {@code spacing} for the lines of the type of a parser extension with the id {@code typeId}. */
    public PageLayout withCustomSpacing(String typeId, Spacing spacing) {
        Map<String, Spacing> changed = new TreeMap<>(customSpacings);
        changed.put(Objects.requireNonNull(typeId), Objects.requireNonNull(spacing));
        return new PageLayout(paper, margins, spacings, changed, numberPlaces);
    }
}
