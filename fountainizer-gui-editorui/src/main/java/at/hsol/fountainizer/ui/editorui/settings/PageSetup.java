package at.hsol.fountainizer.ui.editorui.settings;

import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.core.api.types.PageLayout;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Properties;

/**
 * The page layout of all scripts (spec, 4.14): a template on a paper, or own values. Kept in
 * {@code ~/.fountainizer/settings.properties}: {@code page.paper}, {@code page.template} ({@code custom} for own
 * values) and every value in mm ({@code page.margin.top}, {@code page.dialogue.left}, {@code page.dialogue.align}
 * …). Missing or unreadable entries have the values of the template, Fountainizer on US Letter by default.
 *
 * @param template the template the values are from; null if the user changed them (own values)
 * @param layout   the layout used for preview, export and the editor
 */
public record PageSetup(PageLayout.Template template, PageLayout layout) {

    static final float POINTS_PER_MM = 72 / 25.4F;

    private static final System.Logger LOG = System.getLogger(PageSetup.class.getName());
    private static final String PREFIX = "page.";
    private static final String PAPER = PREFIX + "paper";
    private static final String TEMPLATE = PREFIX + "template";
    private static final String CUSTOM = "custom";

    public PageSetup {
        Objects.requireNonNull(layout);
    }

    /** Fountainizer on US Letter: what Fountainizer has always printed. */
    public static PageSetup defaults() {
        return of(PageLayout.Template.FOUNTAINIZER, PageLayout.Paper.LETTER);
    }

    static PageSetup of(PageLayout.Template template, PageLayout.Paper paper) {
        return new PageSetup(template, PageLayout.of(template, paper));
    }

    /** On other paper: a template is laid out for it anew, own values stay. */
    PageSetup withPaper(PageLayout.Paper paper) {
        return template == null ? new PageSetup(null, layout.withPaper(paper)) : of(template, paper);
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
        PageLayout.Paper paper = choice(properties.getProperty(PAPER), PageLayout.Paper.class,
                PageLayout.Paper.LETTER);
        String templateName = properties.getProperty(TEMPLATE, "").strip();
        if (!templateName.equalsIgnoreCase(CUSTOM)) {
            return of(choice(templateName, PageLayout.Template.class, PageLayout.Template.FOUNTAINIZER), paper);
        }
        // own values: on top of the standard, so a missing one is not 0
        PageLayout layout = PageLayout.of(PageLayout.Template.FOUNTAINIZER, paper);
        PageLayout.Margins m = layout.margins();
        layout = layout.withMargins(new PageLayout.Margins(
                points(properties, "margin.top", m.top()), points(properties, "margin.right", m.right()),
                points(properties, "margin.bottom", m.bottom()), points(properties, "margin.left", m.left())));
        for (LineType type : PageLayout.ELEMENTS) { // each step builds on the layout before
            String key = name(type) + ".";
            PageLayout.Spacing s = layout.spacing(type);
            layout = layout.withSpacing(type, new PageLayout.Spacing(
                    points(properties, key + "left", s.left()), points(properties, key + "right", s.right()),
                    points(properties, key + "before", s.before()), points(properties, key + "after", s.after()),
                    choice(properties.getProperty(PREFIX + key + "align"), PageLayout.Alignment.class,
                            s.alignment())));
        }
        return new PageSetup(null, layout);
    }

    /** Writes the page setup to {@code file}; other entries there stay as they are. */
    public void save(Path file) {
        SettingsFile.update(file, entries());
    }

    Map<String, String> entries() {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(PAPER, layout.paper().name().toLowerCase(Locale.ROOT));
        entries.put(TEMPLATE, template == null ? CUSTOM : template.name().toLowerCase(Locale.ROOT));
        PageLayout.Margins m = layout.margins();
        entries.put(PREFIX + "margin.top", mm(m.top()));
        entries.put(PREFIX + "margin.right", mm(m.right()));
        entries.put(PREFIX + "margin.bottom", mm(m.bottom()));
        entries.put(PREFIX + "margin.left", mm(m.left()));
        PageLayout.ELEMENTS.forEach(type -> {
            String key = PREFIX + name(type) + ".";
            PageLayout.Spacing s = layout.spacing(type);
            entries.put(key + "left", mm(s.left()));
            entries.put(key + "right", mm(s.right()));
            entries.put(key + "before", mm(s.before()));
            entries.put(key + "after", mm(s.after()));
            entries.put(key + "align", s.alignment().name().toLowerCase(Locale.ROOT));
        });
        return entries;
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
