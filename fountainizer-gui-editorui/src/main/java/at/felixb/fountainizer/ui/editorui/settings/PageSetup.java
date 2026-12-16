package at.felixb.fountainizer.ui.editorui.settings;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.ui.editorui.common.Colour;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.EnumMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/**
 * The page layout of all scripts: a template on a paper, or own values. Kept in
 * {@code ~/.fountainizer/settings.properties}: {@code page.paper}, {@code page.template} ({@code custom} for own
 * values) and every value in mm ({@code page.margin.top}, {@code page.dialogue.left}, {@code page.dialogue.align}
 * …), with where the numbers of an element stand ({@code page.action.number}: left, right or both;
 * {@code page.action.numberGap} in mm). Missing or unreadable entries have the values of the template, Fountainizer on US Letter by default.
 * <p>
 * Header and footer of the pages are kept with a template as well as with own values, and stay when the template or
 * the paper changes: {@code page.headerFooter} (true or false), {@code page.headerFooter.lineAbove} and
 * {@code page.headerFooter.lineBelow} in pt, {@code page.headerFooter.background} ({@code #rrggbb}, or {@code none}),
 * and what each of the six places holds, {@code page.header.left}, {@code page.header.center},
 * {@code page.header.right}, {@code page.footer.left} and so on ({@code title}, {@code page_number} … or
 * {@code none}). Without any of these six the header holds the title and the page number.
 * <p>
 * The types of lines of parser extensions have their own entries, {@code page.custom.<id of the type>.left} and so on,
 * only for a type whose spacing the user changed. They count with a template as well as with own values, stay when
 * the template or the paper changes, and are kept for types whose plugin is not active, so they are there again when
 * it is.
 *
 * @param template the template the values are from; null if the user changed them (own values)
 * @param layout   the layout used for preview, export and the editor
 */
public record PageSetup(ScriptPageLayout.Template template, ScriptPageLayout layout) {

    static final float POINTS_PER_MM = 72 / 25.4F;

    private static final System.Logger LOG = System.getLogger(PageSetup.class.getName());
    private static final String PREFIX = "page.";
    private static final String PAPER = PREFIX + "paper";
    private static final String TEMPLATE = PREFIX + "template";
    private static final String CUSTOM = "custom";
    private static final String CUSTOM_PREFIX = PREFIX + "custom.";
    private static final String HEADER_FOOTER = PREFIX + "headerFooter";
    /** No background, or nothing in a place of header or footer. */
    private static final String NONE = "none";
    private static final List<String> SPACING_FIELDS = List.of("left", "right", "before", "after", "align");

    public PageSetup {
        Objects.requireNonNull(layout);
    }

    /** Fountainizer on US Letter: what Fountainizer has always printed. */
    public static PageSetup defaults() {
        return of(ScriptPageLayout.Template.FOUNTAINIZER, ScriptPageLayout.Paper.LETTER);
    }

    static PageSetup of(ScriptPageLayout.Template template, ScriptPageLayout.Paper paper) {
        return new PageSetup(template, ScriptPageLayout.of(template, paper));
    }

    /**
     * On other paper: a template is laid out for it anew, own values stay. The spacings of types of parser
     * extensions stay in both cases.
     */
    PageSetup withPaper(ScriptPageLayout.Paper paper) {
        return template == null ? new PageSetup(null, layout.withPaper(paper))
                : of(template, paper).withCustomSpacings(layout.customSpacings())
                .withHeaderFooter(layout.headerFooter());
    }

    /** The values of {@code newTemplate} on the same paper; the spacings of types of parser extensions stay. */
    PageSetup withTemplate(ScriptPageLayout.Template newTemplate) {
        return of(newTemplate, layout.paper()).withCustomSpacings(layout.customSpacings())
                .withHeaderFooter(layout.headerFooter());
    }

    /**
     * The same setup with {@code bars} as header and footer; the template stays, header and footer do not make the
     * values own ones.
     */
    PageSetup withHeaderFooter(ScriptPageLayout.HeaderFooter bars) {
        return new PageSetup(template, layout.withHeaderFooter(bars));
    }

    /**
     * The same setup with {@code spacing} for the type of a parser extension with the id {@code typeId}; null takes
     * the user's spacing of the type away, so its default counts again. The template stays.
     */
    PageSetup withCustomSpacing(String typeId, ScriptPageLayout.Spacing spacing) {
        Map<String, ScriptPageLayout.Spacing> changed = new TreeMap<>(layout.customSpacings());
        if (spacing == null) {
            changed.remove(typeId);
        } else {
            changed.put(typeId, spacing);
        }
        return withCustomSpacings(changed);
    }

    private PageSetup withCustomSpacings(Map<String, ScriptPageLayout.Spacing> customSpacings) {
        return new PageSetup(template, new ScriptPageLayout(layout.paper(), layout.margins(), layout.spacings(),
                customSpacings, layout.numberPlaces(), layout.headerFooter()));
    }

    // ---- Settings file ----

    /** The page setup in {@code file}; the defaults if there is none. */
    public static PageSetup load(Path file) {
        try {
            return fromProperties(SettingsFile.read(file));
        } catch (IOException e) {
            LOG.log(System.Logger.Level.WARNING, "The page setup could not be read from " + file, e);
            return defaults();
        }
    }

    static PageSetup fromProperties(Properties properties) {
        PageSetup setup = withoutCustomTypes(properties);
        return setup.withCustomSpacings(customSpacings(properties, setup.layout().spacing(LineType.ACTION)))
                .withHeaderFooter(headerFooter(properties));
    }

    /**
     * Header and footer in {@code properties}; a missing or unreadable value is that of
     * {@link ScriptPageLayout.HeaderFooter#NONE}.
     */
    private static ScriptPageLayout.HeaderFooter headerFooter(Properties properties) {
        ScriptPageLayout.HeaderFooter none = ScriptPageLayout.HeaderFooter.NONE;
        boolean printed = Boolean.parseBoolean(properties.getProperty(HEADER_FOOTER, "false").strip());
        Rgb background = none.background();
        String colour = properties.getProperty(HEADER_FOOTER + ".background", "").strip();
        if (!colour.isEmpty() && !colour.equalsIgnoreCase(NONE)) {
            try {
                background = Colour.of(colour);
            } catch (IllegalArgumentException e) {
                LOG.log(System.Logger.Level.WARNING, "Not a colour of header and footer: " + colour);
            }
        }
        return new ScriptPageLayout.HeaderFooter(printed,
                pointValue(properties, "headerFooter.lineAbove", none.lineAbove()),
                pointValue(properties, "headerFooter.lineBelow", none.lineBelow()), background, fields(properties));
    }

    /** What the places of header and footer hold; the standard if the file names none of the places. */
    private static Map<ScriptPageLayout.HeaderFooter.Place, ScriptPageLayout.HeaderFooter.Field> fields(
            Properties properties) {
        Map<ScriptPageLayout.HeaderFooter.Place, ScriptPageLayout.HeaderFooter.Field> fields =
                new EnumMap<>(ScriptPageLayout.HeaderFooter.Place.class);
        boolean named = false;
        for (ScriptPageLayout.HeaderFooter.Place place : ScriptPageLayout.HeaderFooter.Place.values()) {
            String value = properties.getProperty(placeKey(place));
            if (value == null) {
                continue;
            }
            named = true;
            if (!value.strip().equalsIgnoreCase(NONE)) {
                ScriptPageLayout.HeaderFooter.Field field = choice(value, ScriptPageLayout.HeaderFooter.Field.class,
                        null);
                if (field != null) {
                    fields.put(place, field);
                }
            }
        }
        return named ? fields : ScriptPageLayout.HeaderFooter.NONE.fields();
    }

    /** {@code HEADER_LEFT} is {@code page.header.left}, {@code FOOTER_CENTER} is {@code page.footer.center}. */
    private static String placeKey(ScriptPageLayout.HeaderFooter.Place place) {
        return PREFIX + place.name().toLowerCase(Locale.ROOT).replace('_', '.');
    }

    private static PageSetup withoutCustomTypes(Properties properties) {
        ScriptPageLayout.Paper paper = choice(properties.getProperty(PAPER), ScriptPageLayout.Paper.class,
                ScriptPageLayout.Paper.LETTER);
        String templateName = properties.getProperty(TEMPLATE, "").strip();
        if (!templateName.equalsIgnoreCase(CUSTOM)) {
            return of(choice(templateName, ScriptPageLayout.Template.class, ScriptPageLayout.Template.FOUNTAINIZER),
                    paper);
        }
        // own values: on top of the standard, so a missing one is not 0
        ScriptPageLayout layout = ScriptPageLayout.of(ScriptPageLayout.Template.FOUNTAINIZER, paper);
        ScriptPageLayout.Margins m = layout.margins();
        layout = layout.withMargins(new ScriptPageLayout.Margins(
                points(properties, "margin.top", m.top()), points(properties, "margin.right", m.right()),
                points(properties, "margin.bottom", m.bottom()), points(properties, "margin.left", m.left())));
        for (LineType type : ScriptPageLayout.ELEMENTS) { // each step builds on the layout before
            String key = name(type) + ".";
            ScriptPageLayout.Spacing s = layout.spacing(type);
            layout = layout.withSpacing(type, new ScriptPageLayout.Spacing(
                    points(properties, key + "left", s.left()), points(properties, key + "right", s.right()),
                    points(properties, key + "before", s.before()), points(properties, key + "after", s.after()),
                    choice(properties.getProperty(PREFIX + key + "align"), ScriptPageLayout.Alignment.class,
                            s.alignment())));
        }
        for (LineType type : ScriptPageLayout.NUMBERED) { // each step builds on the layout before
            String key = name(type) + ".";
            ScriptPageLayout.NumberPlace place = layout.numberPlace(type);
            layout = layout.withNumberPlace(type, new ScriptPageLayout.NumberPlace(
                    choice(properties.getProperty(PREFIX + key + "number"), ScriptPageLayout.NumberSide.class,
                            place.side()),
                    points(properties, key + "numberGap", place.gap())));
        }
        return new PageSetup(null, layout);
    }

    /**
     * The spacings of types of parser extensions in {@code properties}, by the ids of the types. A value that is
     * missing or unreadable is that of {@code fallback}, the spacing of action.
     */
    private static Map<String, ScriptPageLayout.Spacing> customSpacings(Properties properties,
            ScriptPageLayout.Spacing fallback) {
        Set<String> typeIds = new TreeSet<>();
        for (String key : properties.stringPropertyNames()) {
            if (!key.startsWith(CUSTOM_PREFIX)) {
                continue;
            }
            for (String field : SPACING_FIELDS) {
                String suffix = "." + field;
                if (key.endsWith(suffix) && key.length() > CUSTOM_PREFIX.length() + suffix.length()) {
                    typeIds.add(key.substring(CUSTOM_PREFIX.length(), key.length() - suffix.length()));
                }
            }
        }
        Map<String, ScriptPageLayout.Spacing> spacings = new TreeMap<>();
        for (String typeId : typeIds) {
            String key = "custom." + typeId + ".";
            spacings.put(typeId, new ScriptPageLayout.Spacing(
                    points(properties, key + "left", fallback.left()),
                    points(properties, key + "right", fallback.right()),
                    points(properties, key + "before", fallback.before()),
                    points(properties, key + "after", fallback.after()),
                    choice(properties.getProperty(PREFIX + key + "align"), ScriptPageLayout.Alignment.class,
                            fallback.alignment())));
        }
        return spacings;
    }

    /**
     * Writes the page setup to {@code file} in a single write: the entries of types of parser extensions that are no
     * longer in it are removed, all other entries there stay as they are.
     */
    public void save(Path file) {
        SettingsFile.replace(file, key -> key.startsWith(CUSTOM_PREFIX), entries());
    }

    Map<String, String> entries() {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(PAPER, layout.paper().name().toLowerCase(Locale.ROOT));
        entries.put(TEMPLATE, template == null ? CUSTOM : template.name().toLowerCase(Locale.ROOT));
        ScriptPageLayout.Margins m = layout.margins();
        entries.put(PREFIX + "margin.top", mm(m.top()));
        entries.put(PREFIX + "margin.right", mm(m.right()));
        entries.put(PREFIX + "margin.bottom", mm(m.bottom()));
        entries.put(PREFIX + "margin.left", mm(m.left()));
        ScriptPageLayout.ELEMENTS.forEach(type -> {
            String key = PREFIX + name(type) + ".";
            ScriptPageLayout.Spacing s = layout.spacing(type);
            entries.put(key + "left", mm(s.left()));
            entries.put(key + "right", mm(s.right()));
            entries.put(key + "before", mm(s.before()));
            entries.put(key + "after", mm(s.after()));
            entries.put(key + "align", s.alignment().name().toLowerCase(Locale.ROOT));
        });
        ScriptPageLayout.NUMBERED.forEach(type -> {
            String key = PREFIX + name(type) + ".";
            ScriptPageLayout.NumberPlace place = layout.numberPlace(type);
            entries.put(key + "number", place.side().name().toLowerCase(Locale.ROOT));
            entries.put(key + "numberGap", mm(place.gap()));
        });
        ScriptPageLayout.HeaderFooter bars = layout.headerFooter();
        entries.put(HEADER_FOOTER, Boolean.toString(bars.printed()));
        entries.put(HEADER_FOOTER + ".lineAbove", String.format(Locale.ROOT, "%.2f", bars.lineAbove()));
        entries.put(HEADER_FOOTER + ".lineBelow", String.format(Locale.ROOT, "%.2f", bars.lineBelow()));
        entries.put(HEADER_FOOTER + ".background", bars.background() == null ? NONE : Colour.hex(bars.background()));
        for (ScriptPageLayout.HeaderFooter.Place place : ScriptPageLayout.HeaderFooter.Place.values()) {
            ScriptPageLayout.HeaderFooter.Field field = bars.fields().get(place);
            entries.put(placeKey(place), field == null ? NONE : field.name().toLowerCase(Locale.ROOT));
        }
        layout.customSpacings().forEach((typeId, s) -> {
            String key = CUSTOM_PREFIX + typeId + ".";
            entries.put(key + "left", mm(s.left()));
            entries.put(key + "right", mm(s.right()));
            entries.put(key + "before", mm(s.before()));
            entries.put(key + "after", mm(s.after()));
            entries.put(key + "align", s.alignment().name().toLowerCase(Locale.ROOT));
        });
        return entries;
    }

    /**
     * The spacing of the lines of {@code type} in the print, the same as {@link ScriptPageLayout#spacing(Line)} gives
     * for
     * them: the spacing the layout has for the type, else the default of the type, else the spacing of action.
     */
    public static ScriptPageLayout.Spacing spacing(ScriptPageLayout layout, CustomLineType type) {
        ScriptPageLayout.Spacing changed = layout.customSpacings().get(type.id());
        if (changed != null) {
            return changed;
        }
        return type.spacing().map(ScriptPageLayout.Spacing::of).orElseGet(() -> layout.spacing(LineType.ACTION));
    }

    /** {@code HEADING} is {@code heading}; in keys and messages. */
    static String name(LineType type) {
        return type.name().toLowerCase(Locale.ROOT);
    }

    static float toMm(float points) {
        return points / POINTS_PER_MM;
    }

    static float toPoints(double mm) {
        return (float) mm * POINTS_PER_MM;
    }

    private static String mm(float points) {
        return String.format(Locale.ROOT, "%.2f", toMm(points));
    }

    private static float points(Properties properties, String key, float fallback) {
        String value = properties.getProperty(PREFIX + key);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            float mm = Float.parseFloat(value.strip());
            return mm >= 0 && Float.isFinite(mm) ? toPoints(mm) : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    /** A value in pt, not in mm like the others; 0 or more. */
    private static float pointValue(Properties properties, String key, float fallback) {
        String value = properties.getProperty(PREFIX + key);
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            float points = Float.parseFloat(value.strip());
            return points >= 0 && Float.isFinite(points) ? points : fallback;
        } catch (NumberFormatException e) {
            return fallback;
        }
    }

    private static <E extends Enum<E>> E choice(String value, Class<E> type, E fallback) {
        if (value == null || value.isBlank()) {
            return fallback;
        }
        try {
            return Enum.valueOf(type, value.strip().toUpperCase(Locale.ROOT));
        } catch (IllegalArgumentException e) {
            return fallback;
        }
    }
}
