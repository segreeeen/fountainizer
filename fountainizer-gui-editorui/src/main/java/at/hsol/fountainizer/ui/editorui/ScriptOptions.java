package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.Options;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * What the print of one script contains (spec, 4.17): preview and export follow it. Kept in the script itself, as
 * the title page entry {@code Fountainizer:} with what differs from the defaults, e.g.
 * {@code Fountainizer: no character page, characters by takes, highlight KÖNIG}. Without the entry, or for words it
 * does not know, the defaults hold.
 *
 * @param titlePage     print the title page
 * @param characterPage print the character index
 * @param sort          order of the character index
 * @param takeNumbers   print take numbers next to character lines
 * @param pageNumbers   print page numbers
 * @param highlight     the character whose lines are printed in red; empty for none
 */
record ScriptOptions(boolean titlePage, boolean characterPage, Options.SortMode sort, boolean takeNumbers,
                     boolean pageNumbers, String highlight) {

    /** The key of the entry on the title page. */
    static final String KEY = "Fountainizer";
    static final ScriptOptions DEFAULTS = new ScriptOptions(true, true, Options.SortMode.BY_NAME, true, true, "");

    private static final String NO_TITLE_PAGE = "no title page";
    private static final String NO_CHARACTER_PAGE = "no character page";
    private static final String BY_TAKES = "characters by takes";
    private static final String NO_TAKE_NUMBERS = "no take numbers";
    private static final String NO_PAGE_NUMBERS = "no page numbers";
    private static final String HIGHLIGHT = "highlight ";

    ScriptOptions {
        sort = sort == null ? Options.SortMode.BY_NAME : sort;
        highlight = highlight == null ? "" : highlight.strip();
    }

    /** The options of a script: those on its title page, else the defaults. */
    static ScriptOptions of(String text) {
        return parse(TitlePage.of(text).value(KEY));
    }

    /** The value of the entry; null or empty: the defaults. */
    static ScriptOptions parse(String value) {
        if (value == null || value.isBlank()) {
            return DEFAULTS;
        }
        boolean titlePage = true;
        boolean characterPage = true;
        Options.SortMode sort = Options.SortMode.BY_NAME;
        boolean takeNumbers = true;
        boolean pageNumbers = true;
        String highlight = "";
        for (String part : value.split(",")) {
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
                    }
                }
            }
        }
        return new ScriptOptions(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight);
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
        if (!highlight.isEmpty()) {
            parts.add(HIGHLIGHT + highlight);
        }
        return String.join(", ", parts);
    }

    /** Sets these options and the page layout of the settings. */
    <T extends Options> T applyTo(T options) {
        options.setPrintTitlePage(titlePage);
        options.setPrintCharacterPage(characterPage);
        options.setSortCharacters(sort);
        options.setPrintTakeNumbers(takeNumbers);
        options.setPrintPageNumbers(pageNumbers);
        options.setCustomCharacterScript(!highlight.isEmpty());
        options.setCustomCharacter(highlight.isEmpty() ? null : highlight);
        options.setPageLayout(Theme.pageLayout()); // not an option of the script: the same for all (spec, 4.14)
        return options;
    }
}
