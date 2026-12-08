package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.CharacterInfo;
import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.Note;
import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.core.api.parser.StylizedTextPart;
import at.hsol.fountainizer.core.api.types.LineType;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;

import java.nio.file.Path;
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
        view.onParsed(() -> {
            updateName();
            notes.set(List.copyOf(view.parsed().metaData().getNotes()));
            outline.set(ScriptOutline.of(view.parsed()));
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

    String text() {
        return view.text();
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
        view.replaceText(text);
    }

    /**
     * Gives the script these title page and options (spec, 4.17), as one change that can be undone. In a new script
     * the cursor goes to the end, below the title page.
     */
    void apply(ScriptProperties properties, boolean newScript) {
        properties.editOf(text()).ifPresent(edit -> view.replace(edit, newScript));
    }

    /** The title page and options the script has now. */
    ScriptProperties properties() {
        return ScriptProperties.of(text());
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
        view.setText(text);
        editsSinceBackup = 0; // the backup has this text
        editsSinceVersion = 0;
        updateName();
    }

    /** Shows the text of a file that was just read. */
    void load(Path file, String text) {
        this.file = file;
        this.savedText = text;
        this.backupKey = BackupStore.keyFor(file);
        view.setText(text);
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
        return TextSearch.lineTypes(view.parsed().content());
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
        String text = view.text();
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
