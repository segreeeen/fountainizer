package at.felixb.fountainizer.ui.simplegui;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.core.api.types.Rgb;

import java.util.Map;

/**
 * The page the simple window prints on: the layout Fountainizer has always printed, on US Letter, without header and
 * footer, with the numbers where they stand unless set. A line of a type of a parser extension has the spacing it
 * brings, else that of action.
 */
final class StandardPage implements PageLayout {

    private record Margins(float top, float right, float bottom, float left) implements PageLayout.Margins {
    }

    private record Spacing(float left, float right, float before, float after, Alignment alignment)
            implements PageLayout.Spacing {
    }

    private record NumberPlace(NumberSide side, float gap) implements PageLayout.NumberPlace {
    }

    /** Header and footer; this window never prints them, so the page word is always English. */
    private record HeaderFooter(boolean printed, float lineAbove, float lineBelow, Rgb background,
                                Map<Place, Field> fields, String pageWord) implements PageLayout.HeaderFooter {
    }

    private static final Margins MARGINS = new Margins(60, 40, 80, 80);
    private static final Spacing NONE = new Spacing(0, 0, 0, 0, Alignment.LEFT);
    /** How far a number stands from the text column: a third of an inch. */
    private static final float NUMBER_GAP = 24;
    private static final HeaderFooter NO_HEADER_FOOTER = new HeaderFooter(false, 0.5F, 0.5F, null,
            Map.of(PageLayout.HeaderFooter.Place.HEADER_LEFT, PageLayout.HeaderFooter.Field.TITLE,
                    PageLayout.HeaderFooter.Place.HEADER_RIGHT, PageLayout.HeaderFooter.Field.PAGE_NUMBER), "Page");

    @Override
    public Paper paper() {
        return Paper.LETTER;
    }

    @Override
    public float paperWidth() {
        return 612;
    }

    @Override
    public float paperHeight() {
        return 792;
    }

    @Override
    public PageLayout.Margins margins() {
        return MARGINS;
    }

    @Override
    public PageLayout.Spacing spacing(LineType type) {
        return switch (type) {
            case HEADING -> new Spacing(80, 0, 0, 0, Alignment.LEFT);
            case ACTION -> new Spacing(0, 40, 0, 0, Alignment.LEFT);
            case PARENTHETICAL -> new Spacing(20, 0, 0, 0, Alignment.LEFT);
            case DIALOGUE -> new Spacing(40, 80, 0, 0, Alignment.LEFT);
            case TRANSITION -> new Spacing(0, 160, 0, 0, Alignment.RIGHT);
            case CENTERED, LYRICS -> new Spacing(0, 40, 0, 10, Alignment.CENTER);
            default -> NONE;
        };
    }

    @Override
    public PageLayout.Spacing spacing(Line line) {
        if (line.getLineType() != LineType.CUSTOM || line.getCustomType().isEmpty()) {
            return spacing(line.getLineType());
        }
        return line.getCustomType().get().spacing().orElseGet(() -> spacing(LineType.ACTION));
    }

    @Override
    public PageLayout.NumberPlace numberPlace(LineType type) {
        return new NumberPlace(type == LineType.HEADING ? NumberSide.BOTH : NumberSide.LEFT, NUMBER_GAP);
    }

    @Override
    public PageLayout.HeaderFooter headerFooter() {
        return NO_HEADER_FOOTER;
    }
}
