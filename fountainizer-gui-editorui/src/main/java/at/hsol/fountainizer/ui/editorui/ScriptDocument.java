package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.Note;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.parser.StylizedTextPart;
import at.hsol.fountainizer.core.api.types.CharacterDetails;
import at.hsol.fountainizer.core.api.types.CharacterDetailsBlock;
import at.hsol.fountainizer.core.api.types.LineType;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;

import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * One open script: its editor in a tab, its preview ({@link ScriptView}), and the file it belongs to.
 * <p>
 * The tab shows the file name, or for a script that was never saved a {@link PlaceholderName}. A dot in front
 * means the text differs from the file.
 */
final class ScriptDocument {

    private static final String MODIFIED_MARK = "• ";

    private final ScriptView view = new ScriptView();
    /** The notes of the parsed text (spec, 4.19), for the list of notes. */
    private final ReadOnlyObjectWrapper<List<Note>> notes = new ReadOnlyObjectWrapper<>(List.of());
    /** The scenes and characters of the parsed text (spec, 4.25, 4.26), for their lists. */
    private final ReadOnlyObjectWrapper<ScriptOutline> outline = new ReadOnlyObjectWrapper<>(ScriptOutline.EMPTY);
    private final Tab tab = new Tab();
    /** The title of the tab; also where a tab is grabbed to drag it ({@link TabDragging}). */
    private final Label tabTitle = new Label();
    private final ReadOnlyStringWrapper name = new ReadOnlyStringWrapper();

    /**
     * What is noted about the characters (spec, 4.35, 6.11), by {@link CharacterDetailsBlock#key}. It is not in the
     * editor: the block is taken from the end of the text when it comes in and added again when it goes out.
     */
    private final Map<String, CharacterDetails> characterDetails = new LinkedHashMap<>();
    /** Null while the script was never saved. */
    private Path file;
    /** The text as it is in the file. */
    private String savedText = "";
    /** Where its backups go ({@link BackupStore}); changes when the script gets a file. */
    private String backupKey = BackupStore.newUnnamedKey();
    /** Changes of the text (a key press, a paste) since the last backup, and since the last kept version. */
    private int editsSinceBackup;
    private int editsSinceVersion;
    /** Where it was exported last, in this session; null before. */
    private Path exportBase;
    /** A tab of the last session: while its text is read, it is empty but not unused. */
    private boolean fromLastSession;

    ScriptDocument() {
        tab.setContent(view.editorNode());
        tab.setGraphic(tabTitle);
        tab.setUserData(this);
        view.onTextChanged(() -> {
            editsSinceBackup++;
            editsSinceVersion++;
            updateName(); // a file's name at once; a placeholder name again once the title page is parsed
        });
        view.editor().onShortcutClick((line, column) -> shortcutClick.accept(line, column));
        view.onParsed(() -> {
            updateName();
            notes.set(List.copyOf(view.parsed().metaData().getNotes()));
            outline.set(ScriptOutline.of(view.parsed()));
            java.util.Set<Integer> links = new java.util.HashSet<>(); // where Strg+click leads (spec, 4.37)
            outline.get().scenes().forEach(scene -> links.add(scene.line()));
            outline.get().characters().forEach(character -> links.addAll(character.takeLines()));
            view.editor().useLinkLines(links);
        });
        updateName();
    }

    /** The document shown in a tab. */
    static ScriptDocument of(Tab tab) {
        return (ScriptDocument) tab.getUserData();
    }

    Tab tab() {
        return tab;
    }

    /** Shown in the preview pane of its window while its tab is in front. */
    Node previewNode() {
        return view.previewNode();
    }

    ScriptView.PreviewMode previewMode() {
        return view.previewMode();
    }

    void showPreview(ScriptView.PreviewMode mode) {
        if (view.previewMode() != mode) {
            view.showPreview(mode);
        }
    }

    Label tabTitle() {
        return tabTitle;
    }

    Optional<Path> file() {
        return Optional.ofNullable(file);
    }

    /** The text of the script as it goes into the file: the editor's text with the block of characters (6.11). */
    String text() {
        return CharacterDetailsBlock.join(view.text(), characterDetails.values());
    }

    /** The text as the editor shows it, without the block of characters. */
    String editorText() {
        return view.text();
    }

    /** Takes the block of characters from the end of {@code text}; the rest is for the editor. */
    private String takeCharacterDetails(String text) {
        CharacterDetailsBlock.Split split = CharacterDetailsBlock.split(text);
        characterDetails.clear();
        characterDetails.putAll(split.details());
        view.useCharacterDetails(List.copyOf(characterDetails.values()));
        return split.script();
    }

    /** What is noted about the character {@code name}; empty details if nothing. */
    CharacterDetails characterDetails(String name) {
        CharacterDetails details = characterDetails.get(CharacterDetailsBlock.key(name));
        return details != null ? details : CharacterDetails.empty(name);
    }

    /** Notes {@code details} for its character; the script counts as changed (spec, 4.35). */
    void noteCharacterDetails(CharacterDetails details) {
        String key = CharacterDetailsBlock.key(details.name());
        if (details.equals(characterDetails.get(key)) || details.isEmpty() && !characterDetails.containsKey(key)) {
            return;
        }
        if (details.isEmpty()) {
            characterDetails.remove(key);
        } else {
            characterDetails.put(key, details);
        }
        characterDetailsChanged();
    }

    /**
     * {@code details} with those of {@code from} moved to {@code to}, merged into those it has (renaming, merging;
     * spec, 4.36), and {@code from} replaced by {@code to} where a character is noted as not a typo of it (4.44).
     */
    private static Map<String, CharacterDetails> movedDetails(Map<String, CharacterDetails> details, String from,
                                                             String to) {
        Map<String, CharacterDetails> moved = new LinkedHashMap<>(details);
        CharacterDetails taken = moved.remove(CharacterDetailsBlock.key(from));
        if (taken != null) {
            String key = CharacterDetailsBlock.key(to);
            CharacterDetails existing = moved.get(key);
            moved.put(key, existing == null ? taken.withName(to) : existing.mergedWith(taken));
        }
        moved.replaceAll((key, character) -> character.withNotTypoOfRenamed(from, to));
        moved.values().removeIf(CharacterDetails::isEmpty);
        return moved;
    }

    /**
     * Gives the characters {@code names} the name {@code to} in the character lines of the script, as one change
     * that can be undone, and moves their details to it: renaming one (spec, 4.35) or merging several into one
     * (4.36). Undoing the change also gives back the details as they were; doing it again moves them again. The
     * running text keeps the names.
     */
    void renameCharacters(List<String> names, String to) {
        java.util.Set<String> keys = new java.util.HashSet<>();
        names.forEach(name -> keys.add(CharacterDetailsBlock.key(name)));
        Map<String, CharacterDetails> before = new LinkedHashMap<>(characterDetails);
        Map<String, CharacterDetails> after = before;
        for (String name : names) { // each step builds on the details before
            after = movedDetails(after, name, to);
        }
        Map<String, CharacterDetails> moved = after;
        view.editor().edit(CharacterRenaming.edits(editorText(), lineTypes(), keys, to),
                new ScriptEditor.UndoHook(() -> useDetails(before), () -> useDetails(moved)));
        useDetails(moved);
    }

    /** Puts these details in place of those noted; the script counts as changed if they differ. */
    private void useDetails(Map<String, CharacterDetails> details) {
        if (details.equals(characterDetails)) {
            return;
        }
        characterDetails.clear();
        characterDetails.putAll(details);
        characterDetailsChanged();
    }

    private void characterDetailsChanged() {
        view.useCharacterDetails(List.copyOf(characterDetails.values()));
        editsSinceBackup++;
        editsSinceVersion++;
        updateName();
    }

    /** File name or placeholder, without the mark for changes. */
    ReadOnlyStringProperty nameProperty() {
        return name.getReadOnlyProperty();
    }

    /** The text as it is in the file; empty for a script without one. */
    String savedText() {
        return savedText;
    }

    String backupKey() {
        return backupKey;
    }

    int editsSinceBackup() {
        return editsSinceBackup;
    }

    int editsSinceVersion() {
        return editsSinceVersion;
    }

    /** The current text was backed up, and kept as a version if {@code versionKept}. */
    void backedUp(boolean versionKept) {
        editsSinceBackup = 0;
        if (versionKept) {
            editsSinceVersion = 0;
        }
    }

    /** Replaces the text, e.g. by a version from the backups; can be undone. */
    void replaceText(String text) {
        view.replaceText(takeCharacterDetails(text));
    }

    /**
     * Gives the script these title page and options (spec, 4.17), as one change that can be undone. In a new script
     * the cursor goes to the end, below the title page.
     */
    void apply(ScriptProperties properties, boolean newScript) {
        properties.editOf(editorText()).ifPresent(edit -> view.replace(edit, newScript));
    }

    /** The title page and options the script has now. */
    ScriptProperties properties() {
        return ScriptProperties.of(editorText());
    }

    /** Where it was exported last ({@link Exporter}), so the next export goes there too. */
    Optional<Path> exportBase() {
        return Optional.ofNullable(exportBase);
    }

    void exported(Path base) {
        this.exportBase = base;
    }

    /** The characters of the script as written in it ("McCLANE"), from the latest parse. */
    List<String> characterNames() {
        return view.parsed().metaData().getCharacters().stream().map(CharacterInfo::getDisplayName).toList();
    }

    /** Does an action of the toolbar on this script (spec, 4.12). */
    void run(EditorAction action) {
        view.run(action);
    }

    /** A new script nobody has typed into: opening a file may replace it. */
    boolean isUnused() {
        return file == null && !fromLastSession && text().isEmpty();
    }

    /** The script is a tab of the last session; its backups are under {@code key}, its text comes later. */
    void restoring(String key) {
        this.backupKey = key;
        this.fromLastSession = true;
    }

    /** Shows the newest backup of a script without file, from the last session. */
    void restored(String text) {
        view.setText(takeCharacterDetails(text));
        editsSinceBackup = 0; // the backup has this text
        editsSinceVersion = 0;
        updateName();
    }

    /** Shows the text of a file that was just read. */
    void load(Path file, String text) {
        this.file = file;
        this.savedText = text;
        this.backupKey = BackupStore.keyFor(file);
        view.setText(takeCharacterDetails(text));
        editsSinceBackup = 0; // loading is no edit: the file has this text
        editsSinceVersion = 0;
        updateName();
    }

    /**
     * Remembers that {@code text} is now what is in {@code file}. A new file gives the script a new
     * {@link #backupKey()}; moving the backups is up to the caller.
     */
    void saved(Path file, String text) {
        this.file = file;
        this.savedText = text;
        this.backupKey = BackupStore.keyFor(file);
        updateName();
    }

    void requestFocus() {
        view.requestFocus();
    }

    /** The notes of the script, in their order; new after every parse that changed them. */
    ReadOnlyObjectProperty<List<Note>> notesProperty() {
        return notes.getReadOnlyProperty();
    }

    /** The scenes and characters of the script; new after every parse. */
    ReadOnlyObjectProperty<ScriptOutline> outlineProperty() {
        return outline.getReadOnlyProperty();
    }

    /** The line of the cursor, from 0, as in the parsed text. */
    int cursorLine() {
        return view.cursorLine();
    }

    /** Puts the cursor there and shows it (lines and columns from 0, as in the parsed text). */
    void goTo(int line, int column) {
        view.goTo(line, column);
    }

    /** The editor of the text, for the search (spec, 4.30). */
    ScriptEditor editor() {
        return view.editor();
    }

    /** Line types by line, from the newest parse (it may be of the text before the last change). */
    Map<Integer, LineType> lineTypes() {
        return LineTypes.of(view.parsed().content());
    }

    /** What a click with Strg in the text shows (spec, 4.37); set by the window the script is in front of. */
    private java.util.function.BiConsumer<Integer, Integer> shortcutClick = (line, column) -> { };

    /** A click with Strg at line and column (from 0) goes to {@code shown} from now on. */
    void onShortcutClick(java.util.function.BiConsumer<Integer, Integer> shown) {
        shortcutClick = shown;
    }

    /** {@code listener} runs whenever the text has been parsed anew. */
    void onParsed(Runnable listener) {
        view.onParsed(listener);
    }

    /** Stops the background work of the preview; the document is not used any more. */
    void close() {
        view.close();
    }

    private void updateName() {
        String text = text();
        name.set(file != null ? file.getFileName().toString() : placeholderName(view.parsed(), text));
        tabTitle.setText((text.equals(savedText) ? "" : MODIFIED_MARK) + name.get());
    }

    /** The name of a script that was never saved, see {@link PlaceholderName}. */
    static String placeholderName(ParserResult script, String text) {
        String placeholder = PlaceholderName.of(title(script), text);
        return placeholder.isEmpty() ? Messages.get("document.untitled") : placeholder;
    }

    /** The title of the title page without markup, or null if there is none. */
    private static String title(ParserResult script) {
        List<Line> titleLines = script.content().getTitlepageLines().get(LineType.TITLEPAGE_TITLE);
        if (titleLines == null) {
            return null;
        }
        return titleLines.stream().map(ScriptDocument::withoutMarkup).collect(Collectors.joining(" "));
    }

    private static String withoutMarkup(Line line) {
        return line.getRichString().getStylizedTextParts().stream()
                .filter(part -> !part.isComment())
                .map(StylizedTextPart::getText)
                .collect(Collectors.joining());
    }
}
