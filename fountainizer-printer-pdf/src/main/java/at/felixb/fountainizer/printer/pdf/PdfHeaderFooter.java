package at.felixb.fountainizer.printer.pdf;

import at.felixb.fountainizer.core.api.parser.Content;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.types.PageLayout.HeaderFooter.Field;
import at.felixb.fountainizer.core.api.types.PageLayout.HeaderFooter.Place;
import at.felixb.fountainizer.core.api.types.PageLayout;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

/**
 * How the PDF prints header and footer ({@link PageLayout.HeaderFooter}). Each bar is {@link #HEIGHT} high and as
 * wide as the text column, {@link #GAP} away from it: the header above, the footer below, so they take no room from
 * the text; {@link #space} is how much of the margin each needs. The lines are black and lie outside a bar, one on
 * its top edge and one on its bottom edge. The texts are in Courier Prime, 12 pt, like the script. The page number
 * below the text, which the pages have without this, is left out where a bar holds the page number or the footer is
 * printed ({@link #replacesPageNumber}).
 */
public final class PdfHeaderFooter {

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

    /** The bar at the top of a page or the one at the bottom. */
    public enum Bar {
        HEADER, FOOTER
    }

    private PdfHeaderFooter() {
    }

    /** The bar {@code place} is in. */
    public static Bar bar(Place place) {
        return place.ordinal() < 3 ? Bar.HEADER : Bar.FOOTER;
    }

    /** The column of {@code place} in its bar: 0 for the left, 1 for the middle, 2 for the right. */
    public static int column(Place place) {
        return place.ordinal() % 3;
    }

    /** Whether {@code bar} is printed: header and footer are on and one of its places holds something. */
    public static boolean prints(PageLayout.HeaderFooter bars, Bar bar) {
        return bars.printed() && bars.fields().keySet().stream().anyMatch(place -> bar(place) == bar);
    }

    /**
     * Whether the page number below the text is left out: header and footer are on, and a place holds the page
     * number or the footer is printed, which stands where that page number would be.
     */
    public static boolean replacesPageNumber(PageLayout.HeaderFooter bars) {
        return bars.printed() && (bars.fields().containsValue(Field.PAGE_NUMBER) || prints(bars, Bar.FOOTER));
    }

    /** How much of its margin a bar needs: the bar, its lines and the space to the text column. */
    public static float space(PageLayout.HeaderFooter bars) {
        return bars.lineAbove() + HEIGHT + bars.lineBelow() + GAP;
    }

    /** The texts of a bar, shortened so that they fit next to each other; empty where none. */
    public record Row(String left, String center, String right) {
    }

    /**
     * The texts of {@code bar} on page {@code page} of the script, shortened to {@code width}, the width of the
     * bar. The texts at the left and the right get their room first, the one in the middle stays centered and
     * gets what is left between them; a text that does not fit is cut and ends with "…", the page number never.
     *
     * @param bars       what the bars hold
     * @param bar        the header or the footer
     * @param content    the script, for the entries of its title page
     * @param scriptName the name of its file without the extension; null if there is none
     * @param page       the number of the page among the pages of the script, from 1
     * @param numbered   whether the pages are numbered ({@code Options#printPageNumber()})
     * @param width      the width of the bar
     */
    public static Row row(PageLayout.HeaderFooter bars, Bar bar, Content content, String scriptName, int page,
                          boolean numbered, float width) {
        int characters = Math.max(0, (int) Math.floor((width - 2 * PADDING) / CHARACTER_WIDTH + 1e-4));
        String[] texts = new String[3];
        boolean[] fixed = new boolean[3];
        bars.fields().forEach((place, field) -> {
            if (bar(place) == bar) {
                texts[column(place)] = text(field, content, scriptName, page, numbered);
                fixed[column(place)] = field == Field.PAGE_NUMBER;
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
        return (Locale.getDefault().getLanguage().equals(Locale.GERMAN.getLanguage()) ? "Seite " : "Page ") + page;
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
                String value = lines.stream().map(PdfHeaderFooter::plainText).map(String::strip)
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
