package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.types.CharacterPageDetail;
import at.hsol.fountainizer.ui.editorui.text.TitlePage;
import at.hsol.fountainizer.ui.editorui.theme.Theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Stream;

/**
 * What the print of one script contains: preview and export follow it. Kept in the script itself, as
 * the title page entry {@code Fountainizer:} with what differs from the defaults, e.g.
 * {@code Fountainizer: no character page, characters by takes, highlight KÖNIG}. Without the entry, or for words it
 * does not know, the defaults hold. The entry also names the plugins whose parser extensions the script uses, as
 * {@code plugins at.example.sounds at.example.music}: the ids apart by spaces, as commas part the options.
 *
 * @param titlePage     print the title page
 * @param characterPage print the character index
 * @param sort          order of the character index
 * @param takeNumbers   print take numbers next to character lines
 * @param pageNumbers   print page numbers
 * @param highlight     the character whose lines are printed in red; empty for none
 * @param characterDetails what the character page prints of each character besides name and takes
 * @param plugins       the ids of the plugins whose parser extensions the script uses, sorted; not for printing
 */
public record ScriptOptions(boolean titlePage, boolean characterPage, Options.SortMode sort, boolean takeNumbers,
                     boolean pageNumbers, String highlight, Set<CharacterPageDetail> characterDetails,
                     Set<String> plugins) {

    /** The key of the entry on the title page. */
    public static final String KEY = "Fountainizer";
    public static final ScriptOptions DEFAULTS =
            new ScriptOptions(true, true, Options.SortMode.BY_NAME, true, true, "");
    /** "characters without gender" …: a detail not printed on the character page; all are, unless so. */
    private static final String WITHOUT = "characters without ";

    private static final String NO_TITLE_PAGE = "no title page";
    private static final String NO_CHARACTER_PAGE = "no character page";
    private static final String BY_TAKES = "characters by takes";
    private static final String NO_TAKE_NUMBERS = "no take numbers";
    private static final String NO_PAGE_NUMBERS = "no page numbers";
    private static final String HIGHLIGHT = "highlight ";
    private static final String PLUGINS = "plugins ";

    public ScriptOptions {
        sort = sort == null ? Options.SortMode.BY_NAME : sort;
        highlight = highlight == null ? "" : highlight.strip();
        characterDetails = characterDetails == null || characterDetails.isEmpty()
                ? Set.of() : Set.copyOf(EnumSet.copyOf(characterDetails));
        plugins = plugins == null ? Set.of() : Collections.unmodifiableSortedSet(new TreeSet<>(plugins));
    }

    /** Options without plugins. */
    public ScriptOptions(boolean titlePage, boolean characterPage, Options.SortMode sort, boolean takeNumbers,
                         boolean pageNumbers, String highlight, Set<CharacterPageDetail> characterDetails) {
        this(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight, characterDetails, Set.of());
    }

    /** All details on the character page, as by default. */
    private static Set<CharacterPageDetail> allDetails() {
        return Set.copyOf(EnumSet.allOf(CharacterPageDetail.class));
    }

    /** With all details on the character page, as by default. */
    public ScriptOptions(boolean titlePage, boolean characterPage, Options.SortMode sort, boolean takeNumbers,
                  boolean pageNumbers, String highlight) {
        this(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight, allDetails());
    }

    /** These options with those details on the character page. */
    ScriptOptions withCharacterDetails(Set<CharacterPageDetail> details) {
        return new ScriptOptions(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight, details,
                plugins);
    }

    /** These options naming {@code newPlugins} as the plugins the script uses. */
    public ScriptOptions withPlugins(Set<String> newPlugins) {
        return new ScriptOptions(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight,
                characterDetails, newPlugins);
    }

    /** The options of a script: those on its title page, else the defaults. */
    public static ScriptOptions of(String text) {
        return of(TitlePage.of(text));
    }

    /** The options on a title page; the defaults if it has none. */
    public static ScriptOptions of(TitlePage page) {
        return page.value(KEY).map(ScriptOptions::parse).orElse(DEFAULTS);
    }

    /** The value of the entry; null or empty: the defaults. */
    static ScriptOptions parse(String value) {
        if (value.isBlank()) {
            return DEFAULTS;
        }
        boolean titlePage = true;
        boolean characterPage = true;
        Options.SortMode sort = Options.SortMode.BY_NAME;
        boolean takeNumbers = true;
        boolean pageNumbers = true;
        String highlight = "";
        Set<CharacterPageDetail> details = EnumSet.allOf(CharacterPageDetail.class);
        Set<String> plugins = new TreeSet<>();
        for (String part : value.split(",")) { // a loop: each part sets one of several options
            String word = part.strip().replaceAll("\\s+", " ");
            String lower = word.toLowerCase(Locale.ROOT);
            switch (lower) {
                case NO_TITLE_PAGE -> titlePage = false;
                case NO_CHARACTER_PAGE -> characterPage = false;
                case BY_TAKES -> sort = Options.SortMode.BY_TAKE_COUNT;
                case NO_TAKE_NUMBERS -> takeNumbers = false;
                case NO_PAGE_NUMBERS -> pageNumbers = false;
                default -> {
                    if (lower.startsWith(HIGHLIGHT)) {
                        highlight = word.substring(HIGHLIGHT.length()).strip(); // the name as written
                    } else if (lower.startsWith(PLUGINS)) {
                        Stream.of(word.substring(PLUGINS.length()).split(" ")).filter(id -> !id.isEmpty())
                                .forEach(plugins::add);
                    } else if (lower.startsWith(WITHOUT)) {
                        String name = lower.substring(WITHOUT.length()).strip();
                        Stream.of(CharacterPageDetail.values())
                                .filter(detail -> detail.label(false).toLowerCase(Locale.ROOT).equals(name))
                                .forEach(details::remove);
                    }
                }
            }
        }
        return new ScriptOptions(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight, details,
                plugins);
    }

    /** The value of the entry: what differs from the defaults; empty if nothing does. */
    String format() {
        List<String> parts = new ArrayList<>();
        if (!titlePage) {
            parts.add(NO_TITLE_PAGE);
        }
        if (!characterPage) {
            parts.add(NO_CHARACTER_PAGE);
        }
        if (sort == Options.SortMode.BY_TAKE_COUNT) {
            parts.add(BY_TAKES);
        }
        if (!takeNumbers) {
            parts.add(NO_TAKE_NUMBERS);
        }
        if (!pageNumbers) {
            parts.add(NO_PAGE_NUMBERS);
        }
        Stream.of(CharacterPageDetail.values()).filter(detail -> !characterDetails.contains(detail))
                .map(detail -> WITHOUT + detail.label(false).toLowerCase(Locale.ROOT))
                .forEach(parts::add);
        if (!highlight.isEmpty()) {
            parts.add(HIGHLIGHT + highlight);
        }
        if (!plugins.isEmpty()) {
            parts.add(PLUGINS + String.join(" ", plugins));
        }
        return String.join(", ", parts);
    }

    /** Sets these options and the page layout of the settings. */
    public <T extends Options> T applyTo(T options) {
        options.setPrintTitlePage(titlePage);
        options.setPrintCharacterPage(characterPage);
        options.setSortCharacters(sort);
        options.setPrintTakeNumbers(takeNumbers);
        options.setPrintPageNumbers(pageNumbers);
        options.setCustomCharacterScript(!highlight.isEmpty());
        options.setCustomCharacter(highlight.isEmpty() ? null : highlight);
        options.setCharacterPageDetails(characterDetails);
        options.setPageLayout(Theme.pageLayout()); // not an option of the script: the same for all
        return options;
    }
}
