package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.Options;
import at.felixb.fountainizer.core.api.types.CharacterPageDetail;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.Colour;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerBlock;
import at.felixb.fountainizer.ui.editorui.text.TitlePage;
import at.felixb.fountainizer.ui.editorui.theme.Theme;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumSet;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * What the print of one script contains: preview and export follow it. Kept in the script itself, in the block at its
 * end ({@link FountainizerBlock}), as the entry {@code Options:} with what differs from the defaults, e.g.
 * {@code Options: no character page, characters by takes, mark KÖNIG #fff59d}, and the entry {@code Plugins:} with the
 * ids of the plugins whose parser extensions the script uses, apart by spaces. Without the entries, or for words they
 * do not know, the defaults hold.
 * <p>
 * Older versions kept all of it on the title page, as {@code Fountainizer: no character page, plugins at.example.sounds};
 * a script without these entries in its block is read from there.
 *
 * @param titlePage     print the title page
 * @param characterPage print the character index
 * @param sort          order of the character index
 * @param pageNumbers   print page numbers
 * @param marks         the characters marked in print, each with its colour, in the order they were chosen
 * @param characterDetails what the character page prints of each character besides name and takes
 * @param plugins       the ids of the plugins whose parser extensions the script uses, sorted; not for printing
 * @param numbered      the kinds of lines numbered besides the pages: of {@link Numbering#COUNTED};
 *                      {@link LineType#CHARACTER} for the take numbers next to the names over dialogues
 * @param characterStyle how the name over a dialogue is set apart
 * @param singleBlankLines print empty lines one after another as one
 * @param scriptPerCharacter export one script for each marked character, with only that one marked, instead of one
 *                           script with all of them
 */
public record ScriptOptions(boolean titlePage, boolean characterPage, CharacterOrder sort,
                     boolean pageNumbers, Map<String, Rgb> marks, Set<CharacterPageDetail> characterDetails,
                     Set<String> plugins, Set<LineType> numbered, Set<TextEmphasis> characterStyle,
                     boolean singleBlankLines, boolean scriptPerCharacter) {

    /** The key of the entry on the title page that older versions wrote. */
    public static final String KEY = "Fountainizer";
    /** The key of the entry with the options in the block at the end. */
    public static final String OPTIONS = "Options";
    /** The key of the entry with the plugins in the block at the end. */
    public static final String PLUGINS_ENTRY = "Plugins";
    public static final ScriptOptions DEFAULTS =
            new ScriptOptions(true, true, CharacterOrder.BY_NAME, true, true, "");
    /** "characters without gender" …: a detail not printed on the character page; all are, unless so. */
    private static final String WITHOUT = "characters without ";

    private static final String NO_TITLE_PAGE = "no title page";
    private static final String NO_CHARACTER_PAGE = "no character page";
    private static final String BY_TAKES = "characters by takes";
    private static final String NO_TAKE_NUMBERS = "no take numbers";
    private static final String NO_PAGE_NUMBERS = "no page numbers";
    /** How older versions named the one character printed in red; read as marked in the first colour. */
    private static final String HIGHLIGHT = "highlight ";
    private static final String MARK = "mark ";
    private static final String SCRIPT_PER_CHARACTER = "one script per character";
    private static final String PLUGINS = "plugins ";
    private static final String NUMBERED = "numbered ";
    private static final String NAMES = "character names ";
    private static final String SINGLE_BLANK_LINES = "single blank lines";
    /** The words for the kinds of lines numbered, in the order they are written. */
    private static final Map<LineType, String> NUMBERED_WORDS = numberedWords();
    /** The words for the ways the names are set apart. */
    private static final Map<TextEmphasis, String> STYLE_WORDS = styleWords();

    public ScriptOptions {
        sort = sort == null ? CharacterOrder.BY_NAME : sort;
        marks = marks == null ? Map.of() : Collections.unmodifiableMap(new LinkedHashMap<>(marks));
        characterDetails = characterDetails == null || characterDetails.isEmpty()
                ? Set.of() : Set.copyOf(EnumSet.copyOf(characterDetails));
        plugins = plugins == null ? Set.of() : Collections.unmodifiableSortedSet(new TreeSet<>(plugins));
        numbered = numbered == null ? Set.of() : numbered.stream().filter(Numbering.COUNTED::contains)
                .collect(Collectors.toUnmodifiableSet());
        characterStyle = characterStyle == null ? Set.of() : Set.copyOf(characterStyle);
    }

    /**
     * Without numbered lines besides takes and pages, plain names, the empty lines as written and one script; the
     * character {@code highlight} marked in the first colour, none if it is empty.
     */
    public ScriptOptions(boolean titlePage, boolean characterPage, CharacterOrder sort, boolean takeNumbers,
                         boolean pageNumbers, String highlight, Set<CharacterPageDetail> characterDetails,
                         Set<String> plugins) {
        this(titlePage, characterPage, sort, pageNumbers, marked(highlight), characterDetails, plugins,
                takeNumbers ? Set.of(LineType.CHARACTER) : Set.of(), Set.of(), false, false);
    }

    /** {@code name} marked in the first colour; none if it is empty. */
    private static Map<String, Rgb> marked(String name) {
        return name == null || name.isBlank() ? Map.of() : Map.of(name.strip(), MarkColours.PALETTE.getFirst());
    }

    /** Whether take numbers are printed next to the names over dialogues. */
    public boolean takeNumbers() {
        return numbered.contains(LineType.CHARACTER);
    }

    private static Map<LineType, String> numberedWords() {
        Map<LineType, String> words = new LinkedHashMap<>();
        words.put(LineType.HEADING, "scenes");
        words.put(LineType.ACTION, "action");
        words.put(LineType.TRANSITION, "transitions");
        words.put(LineType.CENTERED, "centered");
        words.put(LineType.LYRICS, "lyrics");
        return Collections.unmodifiableMap(words);
    }

    private static Map<TextEmphasis, String> styleWords() {
        Map<TextEmphasis, String> words = new LinkedHashMap<>();
        words.put(TextEmphasis.BOLD, "bold");
        words.put(TextEmphasis.ITALIC, "italic");
        words.put(TextEmphasis.UNDERLINE, "underlined");
        return Collections.unmodifiableMap(words);
    }

    /** Options without plugins. */
    public ScriptOptions(boolean titlePage, boolean characterPage, CharacterOrder sort, boolean takeNumbers,
                         boolean pageNumbers, String highlight, Set<CharacterPageDetail> characterDetails) {
        this(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight, characterDetails, Set.of());
    }

    /** All details on the character page, as by default. */
    private static Set<CharacterPageDetail> allDetails() {
        return Set.copyOf(EnumSet.allOf(CharacterPageDetail.class));
    }

    /** With all details on the character page, as by default. */
    public ScriptOptions(boolean titlePage, boolean characterPage, CharacterOrder sort, boolean takeNumbers,
                  boolean pageNumbers, String highlight) {
        this(titlePage, characterPage, sort, takeNumbers, pageNumbers, highlight, allDetails());
    }

    /** These options with those details on the character page. */
    ScriptOptions withCharacterDetails(Set<CharacterPageDetail> details) {
        return new ScriptOptions(titlePage, characterPage, sort, pageNumbers, marks, details,
                plugins, numbered, characterStyle, singleBlankLines, scriptPerCharacter);
    }

    /** These options marking {@code newMarks}, in one script or one script for each of them. */
    public ScriptOptions withMarks(Map<String, Rgb> newMarks, boolean perCharacter) {
        return new ScriptOptions(titlePage, characterPage, sort, pageNumbers, newMarks, characterDetails,
                plugins, numbered, characterStyle, singleBlankLines, perCharacter);
    }

    /**
     * What the preview shows of these options: no marked characters, as which ones a file marks is decided only by
     * the export, one script or one for each character; and the empty lines as they are written, as in the editor.
     */
    public ScriptOptions forPreview() {
        return new ScriptOptions(titlePage, characterPage, sort, pageNumbers, Map.of(), characterDetails,
                plugins, numbered, characterStyle, false, false);
    }

    /** These options naming {@code newPlugins} as the plugins the script uses. */
    public ScriptOptions withPlugins(Set<String> newPlugins) {
        return new ScriptOptions(titlePage, characterPage, sort, pageNumbers, marks,
                characterDetails, newPlugins, numbered, characterStyle, singleBlankLines, scriptPerCharacter);
    }

    /**
     * These options with what is numbered besides the pages ({@link LineType#CHARACTER} for the takes), how names are
     * set apart and whether empty lines are joined.
     */
    public ScriptOptions withPrint(Set<LineType> newNumbered, Set<TextEmphasis> newStyle, boolean joinBlankLines) {
        return new ScriptOptions(titlePage, characterPage, sort, pageNumbers, marks,
                characterDetails, plugins, newNumbered, newStyle, joinBlankLines, scriptPerCharacter);
    }

    /**
     * The options of a script: those in the block at its end; without them those on its title page, as older
     * versions wrote them; else the defaults.
     */
    public static ScriptOptions of(String text) {
        FountainizerBlock.Split split = FountainizerBlock.split(text);
        return inBlock(split.entries()) ? of(split.entries()) : of(TitlePage.of(split.script()));
    }

    /** The options on a title page, as older versions wrote them; the defaults if it has none. */
    public static ScriptOptions of(TitlePage page) {
        return page.value(KEY).map(ScriptOptions::parse).orElse(DEFAULTS);
    }

    /** The options in the entries of the block at the end of a script; the defaults for those it does not have. */
    public static ScriptOptions of(Map<String, String> entries) {
        ScriptOptions options = parse(value(entries, OPTIONS));
        Set<String> plugins = Stream.of(value(entries, PLUGINS_ENTRY).split("\\s+"))
                .filter(id -> !id.isEmpty()).collect(Collectors.toSet());
        return options.withPlugins(plugins);
    }

    /** Whether the entries of a block have options or plugins, as a script has them from now on. */
    public static boolean inBlock(Map<String, String> entries) {
        return entries.keySet().stream()
                .anyMatch(key -> key.equalsIgnoreCase(OPTIONS) || key.equalsIgnoreCase(PLUGINS_ENTRY));
    }

    private static String value(Map<String, String> entries, String key) {
        return entries.entrySet().stream().filter(entry -> entry.getKey().equalsIgnoreCase(key))
                .map(Map.Entry::getValue).findFirst().orElse("");
    }

    /**
     * The entries of the block that hold these options: {@code Options:} with what differs from the defaults and
     * {@code Plugins:}, each empty if there is nothing to say.
     */
    public Map<String, String> entries() {
        Map<String, String> entries = new LinkedHashMap<>();
        entries.put(OPTIONS, withPlugins(Set.of()).format());
        entries.put(PLUGINS_ENTRY, String.join(" ", plugins));
        return entries;
    }

    /** The value of the entry; null or empty: the defaults. */
    static ScriptOptions parse(String value) {
        if (value.isBlank()) {
            return DEFAULTS;
        }
        boolean titlePage = true;
        boolean characterPage = true;
        CharacterOrder sort = CharacterOrder.BY_NAME;
        boolean pageNumbers = true;
        Map<String, Rgb> marks = new LinkedHashMap<>();
        boolean scriptPerCharacter = false;
        Set<CharacterPageDetail> details = EnumSet.allOf(CharacterPageDetail.class);
        Set<String> plugins = new TreeSet<>();
        Set<LineType> numbered = new HashSet<>(Set.of(LineType.CHARACTER));
        Set<TextEmphasis> style = new HashSet<>();
        boolean singleBlankLines = false;
        for (String part : value.split(",")) { // a loop: each part sets one of several options
            String word = part.strip().replaceAll("\\s+", " ");
            String lower = word.toLowerCase(Locale.ROOT);
            switch (lower) {
                case NO_TITLE_PAGE -> titlePage = false;
                case NO_CHARACTER_PAGE -> characterPage = false;
                case BY_TAKES -> sort = CharacterOrder.BY_TAKES;
                case NO_TAKE_NUMBERS -> numbered.remove(LineType.CHARACTER);
                case NO_PAGE_NUMBERS -> pageNumbers = false;
                case SINGLE_BLANK_LINES -> singleBlankLines = true;
                case SCRIPT_PER_CHARACTER -> scriptPerCharacter = true;
                default -> {
                    if (lower.startsWith(NUMBERED)) {
                        numbered.addAll(readWords(lower.substring(NUMBERED.length()), NUMBERED_WORDS));
                    } else if (lower.startsWith(NAMES)) {
                        style.addAll(readWords(lower.substring(NAMES.length()), STYLE_WORDS));
                    } else if (lower.startsWith(MARK)) {
                        mark(word.substring(MARK.length()).strip(), marks);
                    } else if (lower.startsWith(HIGHLIGHT)) {
                        mark(word.substring(HIGHLIGHT.length()).strip(), marks);
                    } else if (lower.startsWith(PLUGINS)) {
                        Stream.of(word.substring(PLUGINS.length()).split(" ")).filter(id -> !id.isEmpty())
                                .forEach(plugins::add);
                    } else if (lower.startsWith(WITHOUT)) {
                        String name = lower.substring(WITHOUT.length()).strip();
                        Stream.of(CharacterPageDetail.values())
                                .filter(detail -> detail.name().toLowerCase(Locale.ROOT).equals(name))
                                .forEach(details::remove);
                    }
                }
            }
        }
        return new ScriptOptions(titlePage, characterPage, sort, pageNumbers, marks, details,
                plugins, numbered, style, singleBlankLines, scriptPerCharacter);
    }

    /** The things {@code words} names, apart by spaces, each by its word in {@code names}; unknown words are left out. */
    private static <T> Set<T> readWords(String words, Map<T, String> names) {
        Set<String> written = Set.of(words.split(" "));
        return names.entrySet().stream().filter(entry -> written.contains(entry.getValue()))
                .map(Map.Entry::getKey).collect(Collectors.toSet());
    }

    /**
     * {@code prefix} and the words of the things in {@code chosen}, apart by spaces, in the order of {@code names};
     * none if none of them is chosen.
     */
    private static <T> Optional<String> writeWords(String prefix, Set<T> chosen, Map<T, String> names) {
        List<String> words = names.entrySet().stream().filter(entry -> chosen.contains(entry.getKey()))
                .map(Map.Entry::getValue).toList();
        return words.isEmpty() ? Optional.empty() : Optional.of(prefix + String.join(" ", words));
    }

    /**
     * Adds the character of {@code entry}, "KÖNIG #fff59d", to {@code marks}, with its colour; without one or with one
     * that cannot be read, with the next free colour ({@link MarkColours#next}). The name is kept as written.
     */
    private static void mark(String entry, Map<String, Rgb> marks) {
        int space = entry.lastIndexOf(' ');
        String name = entry;
        Rgb colour = null;
        if (space > 0 && entry.charAt(space + 1) == '#') {
            name = entry.substring(0, space).strip();
            try {
                colour = Colour.of(entry.substring(space + 1));
            } catch (IllegalArgumentException e) {
                colour = null; // the next free colour
            }
        }
        if (!name.isEmpty()) {
            marks.put(name, colour != null ? colour : MarkColours.next(marks.values()));
        }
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
        if (sort == CharacterOrder.BY_TAKES) {
            parts.add(BY_TAKES);
        }
        if (!takeNumbers()) {
            parts.add(NO_TAKE_NUMBERS);
        }
        if (!pageNumbers) {
            parts.add(NO_PAGE_NUMBERS);
        }
        writeWords(NUMBERED, numbered, NUMBERED_WORDS).ifPresent(parts::add);
        writeWords(NAMES, characterStyle, STYLE_WORDS).ifPresent(parts::add);
        if (singleBlankLines) {
            parts.add(SINGLE_BLANK_LINES);
        }
        Stream.of(CharacterPageDetail.values()).filter(detail -> !characterDetails.contains(detail))
                .map(detail -> WITHOUT + detail.name().toLowerCase(Locale.ROOT))
                .forEach(parts::add);
        marks.forEach((name, colour) -> parts.add(MARK + name + " " + Colour.hex(colour)));
        if (scriptPerCharacter) {
            parts.add(SCRIPT_PER_CHARACTER);
        }
        if (!plugins.isEmpty()) {
            parts.add(PLUGINS + String.join(" ", plugins));
        }
        return String.join(", ", parts);
    }

    /** These options for the printers, with the page layout of the settings and without a script name. */
    public PrintOptions toOptions() {
        return toOptions(null);
    }

    /**
     * These options for the printers, with the page layout of the settings.
     *
     * @param scriptName the name in the header of the pages where the script has no title; null for none
     */
    public PrintOptions toOptions(String scriptName) {
        // the page layout is not an option of the script: the same for all
        return new PrintOptions(numbered, characterStyle, pageNumbers, titlePage, characterPage, marks, scriptName,
                Theme.pageLayout(), characterDetails, singleBlankLines);
    }
}
