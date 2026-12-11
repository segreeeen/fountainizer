package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.types.CharacterDetails;
import at.hsol.fountainizer.core.api.types.CharacterDetailsBlock;
import at.hsol.fountainizer.core.api.Options;
import at.hsol.fountainizer.core.api.parser.MetaData;
import at.hsol.fountainizer.core.api.types.LineType;

import java.util.*;
import java.util.regex.Pattern;

class ParserMetaData implements MetaData {
    private int dialogue = 0;
    private int parenthetical = 0;
    private int transition = 0;
    private int action = 0;
    private int lyrics = 0;
    private int centered = 0;
    private int empty = 0;
    /** The number of lines of each type of an extension, by its id. */
    private final Map<String, Integer> customCounts = new TreeMap<>();
    /** What extensions put into the result, by key (plugin spec, 13.5). */
    private final Map<String, Object> extras = new LinkedHashMap<>();
    /** Number of character lines so far = take number of the current character line. */
    private int characterLines = 0;

    private final SceneMetaData sceneMetaData;

    /** Notes and boneyard as the CommentParser found them; the index is the id of their marker. */
    private final List<CommentInfo> comments = new ArrayList<>();
    /** Line number where the body starts; notes before it are on the title page. */
    private int bodyStartLineNr = 0;

    private Options options;

    private static final String CHARACTER_ASSIGNMENT = "=";
    /** Bold/italic stars anywhere, underline marks around the name (https://fountain.io/syntax#emphasis). */
    private static final Pattern EMPHASIS_MARKS = Pattern.compile("\\*+|^_+|_+$");

    private final HashMap<String, CharacterDescription> charRegister = new HashMap<>();

    /**
     * Abbreviation -> characters that define it. Lets {@link #resolveCharacterAbbreviation(String)} avoid scanning
     * the whole register for every line. Kept in sync in {@link #addCharacter(CharacterTokens, String)}, the only place
     * abbreviations are added.
     */
    private final HashMap<String, List<CharacterDescription>> abbreviationIndex = new HashMap<>();

    ParserMetaData(Options options) {
        this.sceneMetaData = new SceneMetaData();
        this.options = options;
    }

    /**
     * Number of character lines, i.e. the take number of the last one. A group line ("ALICE + BOB") is one take,
     * so this can be less than {@link #getTotalTakes()}.
     */
    public int getCharacterLines() {
        return this.characterLines;
    }

    public int getHeading() {
        return this.sceneMetaData.getTotalScenes();
    }

    public int getDialogue() {
        return this.dialogue;
    }

    public int getParenthetical() {
        return this.parenthetical;
    }

    public int getTransition() {
        return this.transition;
    }

    public int getAction() {
        return this.action;
    }

    public int getLyrics() {
        return this.lyrics;
    }

    public int getCentered() {
        return this.centered;
    }

    public int getEmpty() {
        return this.empty;
    }

    /** Keeps a note or boneyard; its id for the marker in the text: unique per parse, never negative. */
    int addComment(CommentInfo comment) {
        comments.add(comment);
        return comments.size() - 1;
    }

    void bodyStartsAt(int lineNr) {
        this.bodyStartLineNr = lineNr;
    }

    @Override
    public Map<String, Integer> getCustomCounts() {
        return Collections.unmodifiableMap(customCounts);
    }

    @Override
    public List<ParserNote> getNotes() {
        return comments.stream()
                .filter(comment -> comment.kind() == CommentInfo.Kind.NOTE && comment.line() >= bodyStartLineNr)
                .map(ParserNote::new)
                .toList();
    }

    public void considerLine(ParserLine l) {
        LineType t = l.getLineType();
        if (t == LineType.HEADING) {
            this.sceneMetaData.inc(l);
        } else if (t == LineType.PARENTHETICAL) {
            this.parenthetical++;
        } else if (t == LineType.LYRICS) {
            this.lyrics++;
        } else if (t == LineType.CENTERED) {
            this.centered++;
        } else if (t == LineType.TRANSITION) {
            this.transition++;
        } else if (t == LineType.CHARACTER) {
            incOrAddCharacter(l);
        } else if (t == LineType.DIALOGUE) {
            this.dialogue++;
        } else if (t == LineType.EMPTY) {
            this.empty++;
        } else if (t == LineType.CUSTOM) {
            l.getCustomType().ifPresent(type -> customCounts.merge(type.id(), 1, Integer::sum));
        } else {
            this.action++;
        }
    }

    /**
     * Takes back what {@link #considerLine} counted for {@code l}, a line of action or of a type of an extension,
     * before it changes its type (plugin spec, 13.5).
     */
    void forgetLine(ParserLine l) {
        if (l.getLineType() == LineType.CUSTOM) {
            l.getCustomType().ifPresent(type -> customCounts.computeIfPresent(type.id(),
                    (id, count) -> count > 1 ? count - 1 : null));
        } else if (l.getLineType() == LineType.ACTION) {
            this.action--;
        }
    }

    void putExtra(String key, Object value) {
        extras.put(key, value);
    }

    @Override
    public Map<String, Object> getExtras() {
        return Collections.unmodifiableMap(extras);
    }

    /** Gives every character what the script's block of characters notes about it, found by its name (spec, 6.11). */
    void applyCharacterDetails(Map<String, CharacterDetails> details) {
        if (details.isEmpty()) {
            return;
        }
        for (CharacterDescription character : charRegister.values()) {
            CharacterDetails noted = details.get(CharacterDetailsBlock.key(character.getDisplayName()));
            if (noted == null) {
                noted = details.get(CharacterDetailsBlock.key(character.getName()));
            }
            if (noted != null) {
                character.setDetails(noted);
            }
        }
    }

    public List<CharacterDescription> getCharacters() {
        LinkedList<CharacterDescription> sortedChars = new LinkedList<>();

        for (Map.Entry<String, CharacterDescription> e : this.charRegister.entrySet())
            sortedChars.add(e.getValue());
        if (this.options.sortCharacters() == Options.SortMode.BY_NAME) {
            sortedChars.sort(Comparator.comparing(CharacterDescription::getName));
            return sortedChars;
        }
        if (this.options.sortCharacters() == Options.SortMode.BY_TAKE_COUNT) {
            // most takes first; equal take counts by name, so the order does not depend on the HashMap
            sortedChars.sort(Comparator.comparing(CharacterDescription::getTakes).reversed()
                    .thenComparing(CharacterDescription::getName));
            return sortedChars;
        }
        throw new IllegalArgumentException("\nsortCharacters has to be set.\n \n...Seriously, how did you get here?\n\nStop screwing around, god damnit. ");
    }

    /**
     * A character name without emphasis: "**BOB**" and "_BOB_" are BOB. The line is still printed as written,
     * emphasis included; only the name in the character register is plain.
     */
    static String withoutEmphasis(String name) {
        return EMPHASIS_MARKS.matcher(name.strip()).replaceAll("").strip();
    }

    /**
     * Removes abbreviation definitions from a character line: "ROBERT = ROB = R" becomes "ROBERT",
     * "ALICE = A + BOB" becomes "ALICE + BOB". Text without {@code =} is returned unchanged.
     */
    static String withoutDefinitions(String text) {
        if (!text.contains(CHARACTER_ASSIGNMENT)) {
            return text;
        }
        return Arrays.stream(text.split("\\+"))
                .map(part -> part.split(CHARACTER_ASSIGNMENT)[0].trim())
                .collect(java.util.stream.Collectors.joining(" + "));
    }

    public String resolveCharacterAbbreviation(String charName) {
        String normalized = format(charName);

        // 1) Direct match on canonical name
        if (charRegister.containsKey(normalized)) {
            return normalized;
        }

        // 2) Match against abbreviations
        List<CharacterDescription> owners = abbreviationIndex.get(normalized);
        if (owners == null) {
            return null;
        }
        if (owners.size() == 1) {
            return owners.get(0).getName();
        }
        // Several characters share this abbreviation: keep the previous behavior (first one in register order).
        return charRegister.values().stream()
                .filter(desc -> desc.getAbbreviations().contains(normalized))
                .map(CharacterDescription::getName)
                .findFirst()
                .orElse(null);
    }


    private void incOrAddCharacter(ParserLine l) {
        // One line is one take, also for a group ("ALICE + BOB"): every speaker's take count goes up by one,
        // and all of them share the take number of this line.
        int take = ++this.characterLines;
        for (String part : l.getText().split("\\+")) {
            CharacterDescription d = incOrAddCharacter(CharacterTokens.parse(format(part)), writtenName(part));
            if (d.getFirstTake() == null) {
                d.setFirstTake(take);
            }
            d.setLastTake(take);
        }
    }

    private CharacterDescription incOrAddCharacter(CharacterTokens tokens, String writtenName) {
        String name = resolveCharacterAbbreviation(tokens.fullName);
        CharacterDescription desc = name == null ? null : charRegister.get(name);
        if (desc == null) {
            return addCharacter(tokens, writtenName);
        }
        desc.incTakes();
        return desc;
    }

    CharacterDescription addCharacter(CharacterTokens tokens, String writtenName) {
        CharacterDescription description = new CharacterDescription(tokens.fullName, writtenName);
        description.getAbbreviations().addAll(tokens.abbreviations);
        description.incTakes();
        this.charRegister.put(description.getName(), description);
        for (String abbreviation : description.getAbbreviations()) {
            abbreviationIndex.computeIfAbsent(abbreviation, k -> new ArrayList<>()).add(description);
        }
        return description;
    }

    /**
     * The name of one speaker as written, without definitions, extension and dual marker:
     * "ROBERT = ROB (V.O.) ^" gives "ROBERT".
     */
    private static String writtenName(String speaker) {
        String name = speaker.split(CHARACTER_ASSIGNMENT)[0].replace("^", "");
        int parPos = name.indexOf('(');
        return withoutEmphasis(parPos > -1 ? name.substring(0, parPos) : name);
    }

    /**
     * Text of a character line for printing: every speaker keeps the name as written and its extension, an
     * abbreviation becomes the full name as first written. "ROB + ALICE (O.S.)" gives "ROBERT + ALICE (O.S.)".
     * Expects the text without definitions and dual marker.
     */
    String displayText(String characterLine) {
        return Arrays.stream(characterLine.split("\\+"))
                .map(String::trim)
                .map(this::displaySpeaker)
                .collect(java.util.stream.Collectors.joining(" + "));
    }

    private String displaySpeaker(String speaker) {
        int parPos = speaker.indexOf('(');
        String name = (parPos > -1 ? speaker.substring(0, parPos) : speaker).trim();
        String extension = parPos > -1 ? " " + speaker.substring(parPos).trim() : "";

        String key = resolveCharacterAbbreviation(name);
        if (key != null && !key.equals(format(name))) {
            name = charRegister.get(key).getDisplayName(); // abbreviation
        }
        return name + extension;
    }

    void endLastScene(int lastLineNr) {
        this.sceneMetaData.endLastScene(lastLineNr);
    }

    /** All scenes in script order. Package-private: scenes are not part of the public API yet. */
    List<SceneDescription> getScenes() {
        return this.sceneMetaData.getScenes();
    }

    /**
     * Parsed representation of lines like:
     *   "Full Name"
     *   "Full Name = FN = F"
     */
    private record CharacterTokens(String fullName, List<String> abbreviations) {

        static CharacterTokens parse(String raw) {
            String[] parts = raw.split(CHARACTER_ASSIGNMENT);
            String fullName = parts[0].trim();

            List<String> abbreviations = new ArrayList<>();
            for (int i = 1; i < parts.length; i++) {
                String abb = parts[i].trim();
                if (!abb.isEmpty()) {
                    abbreviations.add(abb);
                }
            }

            return new CharacterTokens(fullName, abbreviations);
        }

    }

    private String format(String charName) {
        charName = charName.replace("^", "");

        int parPos = charName.indexOf("(");

        if (parPos > -1)
            charName = charName.substring(0, parPos);

        charName = withoutEmphasis(charName);
        charName = charName.toLowerCase();

        return charName;
    }

    /** Sum of the takes of all characters; a group line counts once for every speaker. */
    public int getTotalTakes() {
        return charRegister.values().stream()
                .mapToInt(CharacterDescription::getTakes)
                .sum();
    }
}
