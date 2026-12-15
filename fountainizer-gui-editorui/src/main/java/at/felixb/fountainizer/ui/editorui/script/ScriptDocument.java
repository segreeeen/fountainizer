package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.parser.CharacterInfo;
import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.Note;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.core.api.parser.StylizedTextPart;
import at.felixb.fountainizer.core.api.types.CharacterDetails;
import at.felixb.fountainizer.core.api.types.FountainizerBlock;
import at.felixb.fountainizer.core.api.types.Rgb;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.ui.editorui.backup.BackupStore;
import at.felixb.fountainizer.ui.editorui.common.Icon;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import at.felixb.fountainizer.ui.editorui.dock.TabDragging;
import at.felixb.fountainizer.ui.editorui.editor.ScriptEditor;
import at.felixb.fountainizer.ui.editorui.editor.StatusItem;
import at.felixb.fountainizer.ui.editorui.editor.UndoHook;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.preview.PreviewDocument;
import at.felixb.fountainizer.ui.editorui.print.Exporter;
import at.felixb.fountainizer.ui.editorui.print.ScriptOptions;
import at.felixb.fountainizer.ui.editorui.print.ScriptProperties;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.text.CharacterRenaming;
import at.felixb.fountainizer.ui.editorui.text.LineDiff;
import at.felixb.fountainizer.ui.editorui.text.LineTypes;
import at.felixb.fountainizer.ui.editorui.text.PlaceholderName;
import at.felixb.fountainizer.ui.editorui.text.SceneNumbering;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;
import at.felixb.fountainizer.ui.editorui.text.TitlePage;
import javafx.beans.property.ReadOnlyObjectProperty;
import javafx.beans.property.ReadOnlyObjectWrapper;
import javafx.beans.property.ReadOnlyStringProperty;
import javafx.beans.property.ReadOnlyStringWrapper;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.Tab;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;

import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.atomic.AtomicLong;
import java.util.function.Function;
import java.util.function.BiConsumer;
import java.util.stream.Collectors;

/**
 * One open script: its editor in a tab, its preview ({@link ScriptView}), and the file it belongs to.
 * <p>
 * The tab shows the file name, or for a script that was never saved a {@link PlaceholderName}. A dot in front
 * means the text differs from the file.
 */
public final class ScriptDocument {

    private static final String MODIFIED_MARK = "• ";
    /** Between the mark of a source and the lock in the tab. */
    private static final double TAB_MARK_GAP = 3;

    private final ScriptView view;
    /** Where the values of plugins are shown for this script; closed with it. */
    private final Scope scope = new Scope(this);
    /** The notes of the parsed text, for the list of notes. */
    private final ReadOnlyObjectWrapper<List<Note>> notes = new ReadOnlyObjectWrapper<>(List.of());
    /** The scenes and characters of the parsed text, for their lists. */
    private final ReadOnlyObjectWrapper<ScriptOutline> outline = new ReadOnlyObjectWrapper<>(ScriptOutline.EMPTY);
    private final Tab tab = new Tab();
    /** The title of the tab; also where a tab is grabbed to drag it ({@link TabDragging}). */
    private final Label tabTitle = new Label();
    private static final AtomicLong IDS = new AtomicLong();
    /** Stays the same as long as the script is open. */
    private final String id = "script-" + IDS.incrementAndGet();
    /** Those who want the script to be read only, such as plugins; on the JavaFX thread. */
    private final Set<Object> readOnlyFor = new HashSet<>();
    /** Whether it may be edited; read from any thread. */
    private volatile boolean editable = true;
    private final ReadOnlyStringWrapper name = new ReadOnlyStringWrapper();

    /**
     * What is noted about the characters, by {@link FountainizerBlock#key}. It is not in the editor: the block at the
     * end is taken from the text when it comes in and added again when it goes out.
     */
    private final Map<String, CharacterDetails> characterDetails = new LinkedHashMap<>();
    /**
     * The entries of the block at the end, by their key as written: the options of the script
     * ({@link ScriptOptions#entries()}) and those this version does not know, which are kept. Not in the editor
     * either.
     */
    private final Map<String, String> blockEntries = new LinkedHashMap<>();
    /** The details of the characters as a list, new after every change; for those that follow them. */
    private final ReadOnlyObjectWrapper<List<CharacterDetails>> characterDetailsList =
            new ReadOnlyObjectWrapper<>(List.of());
    /** The options of the script, new after every change; for those that follow them. */
    private final ReadOnlyObjectWrapper<ScriptOptions> optionsValue = new ReadOnlyObjectWrapper<>(ScriptOptions.DEFAULTS);
    /** Null while the script was never saved, and for a script of a source. */
    private Path file;
    /** The source of a plugin the script comes from; null for others. */
    private ScriptSource source;
    /**
     * The source the script came from in the last session, while it is not known whether the plugin opens it again;
     * also the source itself once it is open.
     */
    private ScriptSource.Reference sourceReference;
    /** The text as it is in the file, or at the source. */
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

    /** @param statusItems the elements of the bar under its editor */
    public ScriptDocument(Register<StatusItem> statusItems) {
        view = new ScriptView(statusItems, scope);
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
            Set<Integer> links = new HashSet<>(); // where Strg+click leads
            outline.get().scenes().forEach(scene -> links.add(scene.line()));
            outline.get().characters().forEach(character -> links.addAll(character.takeLines()));
            view.editor().useLinkLines(links);
        });
        updateName();
    }

    /** The document shown in a tab. */
    public static ScriptDocument of(Tab tab) {
        return (ScriptDocument) tab.getUserData();
    }

    public Tab tab() {
        return tab;
    }

    /** Shown in the preview pane of its window while its tab is in front. */
    public Node previewNode() {
        return view.previewNode();
    }

    ScriptView.PreviewMode previewMode() {
        return view.previewMode();
    }

    public void showPreview(ScriptView.PreviewMode mode) {
        if (view.previewMode() != mode) {
            view.showPreview(mode);
        }
    }

    public Label tabTitle() {
        return tabTitle;
    }

    public Optional<Path> file() {
        return Optional.ofNullable(file);
    }

    /** The text of the script as it goes into the file: the editor's text with the block at its end. */
    public String text() {
        return FountainizerBlock.join(view.text(), blockEntries, characterDetails.values());
    }

    /** The text as the editor shows it, without the block at its end. */
    public String editorText() {
        return view.text();
    }

    /**
     * Takes the block from the end of {@code text}; the rest is for the editor. Options on the title page, as older
     * versions wrote them, move into the block: the editor does not show them any more.
     */
    private String takeBlock(String text) {
        FountainizerBlock.Split split = FountainizerBlock.split(text);
        characterDetails.clear();
        characterDetails.putAll(split.details());
        blockEntries.clear();
        blockEntries.putAll(split.entries());
        String script = split.script();
        if (!ScriptOptions.inBlock(blockEntries)) {
            TitlePage page = TitlePage.of(script);
            Optional<TitlePage.TextEdit> without = page.editTo(page.with("", ScriptOptions.KEY), script);
            if (without.isPresent()) {
                putOptions(ScriptOptions.of(page));
                TitlePage.TextEdit edit = without.get();
                script = script.substring(0, edit.start()) + edit.replacement() + script.substring(edit.end());
            }
        }
        view.useBlock(blockEntries, List.copyOf(characterDetails.values()));
        publishBlock();
        return script;
    }

    /** Tells those that follow them the details of the characters and the options as they are now. */
    private void publishBlock() {
        characterDetailsList.set(List.copyOf(characterDetails.values()));
        optionsValue.set(options());
    }

    /** The details of the characters, in the order of the block; a new list after every change. */
    public ReadOnlyObjectProperty<List<CharacterDetails>> characterDetailsProperty() {
        return characterDetailsList.getReadOnlyProperty();
    }

    /** The options of the script; new after every change. */
    public ReadOnlyObjectProperty<ScriptOptions> optionsProperty() {
        return optionsValue.getReadOnlyProperty();
    }

    /** The options of the script, from the block at its end. */
    public ScriptOptions options() {
        return ScriptOptions.of(blockEntries);
    }

    /**
     * Gives the script these options, in the block at its end; the script counts as changed if they differ. Not a
     * change of the text, so undo does not take it back.
     */
    private void useOptions(ScriptOptions options) {
        if (options.equals(options())) {
            return;
        }
        putOptions(options);
        blockChanged();
    }

    /** Puts the entries of {@code options} first in the block, those this version does not know after them. */
    private void putOptions(ScriptOptions options) {
        Map<String, String> others = new LinkedHashMap<>(blockEntries);
        others.keySet().removeIf(key -> ScriptOptions.inBlock(Map.of(key, "")));
        blockEntries.clear();
        options.entries().forEach((key, value) -> {
            if (!value.isEmpty()) {
                blockEntries.put(key, value);
            }
        });
        blockEntries.putAll(others);
    }

    /** What is noted about the character {@code name}; empty details if nothing. */
    public CharacterDetails characterDetails(String name) {
        CharacterDetails details = characterDetails.get(FountainizerBlock.key(name));
        return details != null ? details : CharacterDetails.empty(name);
    }

    /** Notes {@code details} for its character; the script counts as changed. */
    public void noteCharacterDetails(CharacterDetails details) {
        String key = FountainizerBlock.key(details.name());
        if (details.equals(characterDetails.get(key)) || details.isEmpty() && !characterDetails.containsKey(key)) {
            return;
        }
        if (details.isEmpty()) {
            characterDetails.remove(key);
        } else {
            characterDetails.put(key, details);
        }
        blockChanged();
    }

    /**
     * {@code details} with those of {@code from} moved to {@code to}, merged into those it has (when renaming
     * or merging characters), and {@code from} replaced by {@code to} where a character is noted as not a typo of it.
     */
    private static Map<String, CharacterDetails> movedDetails(Map<String, CharacterDetails> details, String from,
                                                             String to) {
        Map<String, CharacterDetails> moved = new LinkedHashMap<>(details);
        CharacterDetails taken = moved.remove(FountainizerBlock.key(from));
        if (taken != null) {
            String key = FountainizerBlock.key(to);
            CharacterDetails existing = moved.get(key);
            moved.put(key, existing == null ? taken.withName(to) : existing.mergedWith(taken));
        }
        moved.replaceAll((key, character) -> character.withNotTypoOfRenamed(from, to));
        moved.values().removeIf(CharacterDetails::isEmpty);
        return moved;
    }

    /**
     * Gives the characters {@code names} the name {@code to} in the character lines of the script, as one change
     * that can be undone, and moves their details to it: renaming one or merging several into one. The character
     * the options mark is renamed too, keeping its colour. Undoing the change also gives back the details and the options as they
     * were; doing it again moves them again. The running text keeps the names.
     */
    public void renameCharacters(List<String> names, String to) {
        Set<String> keys = new HashSet<>();
        names.forEach(name -> keys.add(FountainizerBlock.key(name)));
        Map<String, CharacterDetails> before = new LinkedHashMap<>(characterDetails);
        Map<String, CharacterDetails> after = before;
        for (String name : names) { // each step builds on the details before
            after = movedDetails(after, name, to);
        }
        Map<String, CharacterDetails> moved = after;
        ScriptOptions optionsBefore = options();
        Map<String, Rgb> marks = new LinkedHashMap<>();
        optionsBefore.marks().forEach((name, colour) ->
                marks.putIfAbsent(keys.contains(FountainizerBlock.key(name)) ? to : name, colour));
        ScriptOptions optionsAfter = optionsBefore.withMarks(marks, optionsBefore.scriptPerCharacter());
        view.editor().edit(CharacterRenaming.edits(editorText(), lineTypes(), keys, to),
                new UndoHook(() -> useDetails(before, optionsBefore), () -> useDetails(moved, optionsAfter)));
        useDetails(moved, optionsAfter);
    }

    /** Puts these details and options in place of those noted; the script counts as changed if they differ. */
    private void useDetails(Map<String, CharacterDetails> details, ScriptOptions options) {
        if (!details.equals(characterDetails)) {
            characterDetails.clear();
            characterDetails.putAll(details);
            blockChanged();
        }
        useOptions(options);
    }

    /** What the block at the end holds has changed: the script is parsed again and counts as changed. */
    private void blockChanged() {
        view.useBlock(blockEntries, List.copyOf(characterDetails.values()));
        publishBlock();
        editsSinceBackup++;
        editsSinceVersion++;
        updateName();
    }

    /** File name or placeholder, without the mark for changes. */
    public ReadOnlyStringProperty nameProperty() {
        return name.getReadOnlyProperty();
    }

    /** The text as it is in the file; empty for a script without one. */
    public String savedText() {
        return savedText;
    }

    public String backupKey() {
        return backupKey;
    }

    public int editsSinceBackup() {
        return editsSinceBackup;
    }

    public int editsSinceVersion() {
        return editsSinceVersion;
    }

    /** The current text was backed up, and kept as a version if {@code versionKept}. */
    public void backedUp(boolean versionKept) {
        editsSinceBackup = 0;
        if (versionKept) {
            editsSinceVersion = 0;
        }
    }

    /** Replaces the text, e.g. by a version from the backups; can be undone. */
    public void replaceText(String text) {
        view.replaceText(takeBlock(text));
    }

    /**
     * Gives the script this title page, as one change that can be undone, and these options, which undo does not take
     * back. A new script starts with them: undo cannot take them away, and the cursor goes to the end, below the
     * title page.
     */
    public void apply(ScriptProperties properties, boolean newScript) {
        properties.editOf(editorText()).ifPresent(edit -> view.replace(edit, newScript));
        useOptions(properties.options().withPlugins(options().plugins()));
    }

    /**
     * Makes the block at the end of the script name the plugins whose parser extensions it uses, as part of saving. A
     * plugin that is running is named if the text uses it, and only then; the names of the other plugins stay, as
     * without them it is not known whether the text uses them.
     *
     * @param running the ids of the plugins that are running
     */
    public void namePluginsUsed(Set<String> running) {
        ScriptOptions options = options();
        ParserResult parsed = Parsers.create(PreviewDocument.previewOptions(options)).parse(text());
        useOptions(options.withPlugins(pluginsToName(options.plugins(), running,
                ParserExtensions.shared().usedPlugins(parsed))));
    }

    /**
     * The plugins a script names after saving: of those it {@code named}, the ones that are not {@code running}, and
     * those whose parser extensions it {@code used}.
     */
    static Set<String> pluginsToName(Set<String> named, Set<String> running, Set<String> used) {
        Set<String> plugins = new TreeSet<>(named);
        plugins.removeIf(running::contains);
        plugins.addAll(used);
        return plugins;
    }

    /** Tells from now on whether a plugin the script names is there; above the editor it says if one is not. */
    public void usePluginPresence(Function<String, PluginPresence> presence) {
        view.usePluginPresence(presence);
    }

    /** Which plugins are running has changed: the script says again which of those it names are not. */
    public void pluginsChanged() {
        view.checkPlugins();
    }

    /** The title page and options the script has now. */
    public ScriptProperties properties() {
        return ScriptProperties.of(text());
    }

    /** Where it was exported last ({@link Exporter}), so the next export goes there too. */
    public Optional<Path> exportBase() {
        return Optional.ofNullable(exportBase);
    }

    public void exported(Path base) {
        this.exportBase = base;
    }

    /** The characters of the script as written in it ("McCLANE"), from the latest parse. */
    public List<String> characterNames() {
        return view.parsed().metaData().getCharacters().stream().map(CharacterInfo::getDisplayName).toList();
    }

    /** Does an action of the toolbar on this script. */
    public void run(EditorAction action) {
        view.run(action);
    }

    /**
     * Writes the counted number into the heading of every scene without one of its own, as one step to undo;
     * nothing if all scenes have their numbers.
     */
    public void fixSceneNumbers() {
        String text = editorText();
        ScriptOutline outline = ScriptOutline.of(view.parse(text));
        view.editor().edit(SceneNumbering.fixed(text, outline.scenes()), new UndoHook(() -> { }, () -> { }));
    }

    /** A new script nobody has typed into: opening a file may replace it. */
    public boolean isUnused() {
        return file == null && sourceReference == null && !fromLastSession && text().isEmpty();
    }

    public String id() {
        return id;
    }

    /** Whether the user and plugins may change the text; from any thread. */
    public boolean isEditable() {
        return editable;
    }

    /**
     * {@code holder}, such as a plugin, wants the script to be read only ({@code false}) or no longer. It is read only
     * while anyone wants it so; the tab shows a padlock then.
     */
    public void setEditable(Object holder, boolean wanted) {
        if (wanted) {
            readOnlyFor.remove(holder);
        } else {
            readOnlyFor.add(holder);
        }
        editable = readOnlyFor.isEmpty();
        view.editor().setEditable(editable);
        updateTabGraphic();
    }

    /** The script is a tab of the last session; its backups are under {@code key}, its text comes later. */
    public void restoring(String key) {
        this.backupKey = key;
        this.fromLastSession = true;
    }

    /**
     * Shows the newest backup of a script without file, from the last session. Nothing if the plugin of its source
     * has opened the source again meanwhile: then the script has the text of the source.
     */
    public void restored(String text) {
        if (source != null) {
            return;
        }
        view.setText(takeBlock(text));
        editsSinceBackup = 0; // the backup has this text
        editsSinceVersion = 0;
        updateName();
    }

    /**
     * Shows a text that comes with the editor, such as the example script, in a script without a file. It is no
     * change: the script counts as unchanged and is not backed up, as long as nobody edits it. Saving asks for a
     * file.
     */
    public void showExample(String text) {
        view.setText(takeBlock(text));
        this.savedText = text();
        editsSinceBackup = 0;
        editsSinceVersion = 0;
        updateName();
    }

    /** Shows the text of a file that was just read. */
    public void load(Path file, String text) {
        this.file = file;
        this.backupKey = BackupStore.keyFor(file);
        view.setText(takeBlock(text));
        this.savedText = text(); // as the editor writes it: an older form of the block alone is no change
        editsSinceBackup = 0; // loading is no edit: the file has this text
        editsSinceVersion = 0;
        updateName();
    }

    /** Shows the script of {@code source}, which starts with {@code text}; the source has that text. */
    public void openSource(ScriptSource source, String text) {
        this.source = source;
        this.sourceReference = source.reference();
        this.backupKey = BackupStore.keyFor(source.pluginId(), source.key());
        view.setText(takeBlock(text));
        this.savedText = text(); // as the editor writes it: an older form of the block alone is no change
        editsSinceBackup = 1; // backed up soon, so it is found again even if it is never changed
        editsSinceVersion = 0;
        showSourceMark();
        updateName();
    }

    /** The script is a tab of the last session that came from {@code reference}; its text comes later. */
    public void restoringSource(ScriptSource.Reference reference) {
        this.sourceReference = reference;
    }

    /**
     * The plugin opened the source of this restored script again: from now on it is the script of {@code source}.
     * If the source has another text than the backup, it gets that text, without anything to undo.
     */
    public void sourceReopened(ScriptSource source, String text) {
        this.source = source;
        this.sourceReference = source.reference();
        if (!text.equals(text())) {
            view.setText(takeBlock(text));
            editsSinceBackup++;
        }
        this.savedText = text(); // as the editor writes it: an older form of the block alone is no change
        showSourceMark();
        updateName();
    }

    /** The source of a plugin the script comes from, if it is open. */
    public Optional<ScriptSource> source() {
        return Optional.ofNullable(source);
    }

    /** The source the script comes from, or came from in the last session while it is not open again. */
    public Optional<ScriptSource.Reference> sourceReference() {
        return Optional.ofNullable(sourceReference);
    }

    /** The source has {@code text} now: it counts as saved. */
    public void savedAtSource(String text) {
        this.savedText = text;
        updateName();
    }

    /** The mark of the source before the title, and its tooltip on the title. */
    private void showSourceMark() {
        tabTitle.setTooltip(source.tooltip().map(Tooltip::new).orElse(null));
        updateTabGraphic();
    }

    /** The mark of the source and the lock of a script that can only be read, side by side. */
    private void updateTabGraphic() {
        List<Node> marks = new ArrayList<>();
        if (source != null) {
            source.mark().ifPresent(marks::add);
        }
        if (!editable) {
            marks.add(Icon.LOCK.node());
        }
        tabTitle.setGraphic(marks.isEmpty() ? null : marks.size() == 1 ? marks.getFirst()
                : new HBox(TAB_MARK_GAP, marks.toArray(Node[]::new)));
    }

    /**
     * Remembers that {@code text} is now what is in {@code file}. A new file gives the script a new
     * {@link #backupKey()}; moving the backups is up to the caller.
     */
    public void saved(Path file, String text) {
        this.file = file;
        this.savedText = text;
        this.backupKey = BackupStore.keyFor(file);
        updateName();
    }

    public void requestFocus() {
        view.requestFocus();
    }

    /** The notes of the script, in their order; new after every parse that changed them. */
    public ReadOnlyObjectProperty<List<Note>> notesProperty() {
        return notes.getReadOnlyProperty();
    }

    /** The scenes and characters of the script; new after every parse. */
    public ReadOnlyObjectProperty<ScriptOutline> outlineProperty() {
        return outline.getReadOnlyProperty();
    }

    /** The line of the cursor, from 0, as in the parsed text. */
    public int cursorLine() {
        return view.cursorLine();
    }

    /** Puts the cursor there and shows it (lines and columns from 0, as in the parsed text). */
    public void goTo(int line, int column) {
        view.goTo(line, column);
    }

    /** The editor of the text, for the search. */
    public ScriptEditor editor() {
        return view.editor();
    }

    /**
     * Line types by line, from the newest parse (it may be of the text before the last change). Right after a live
     * renaming is taken back, those of the text it began with, which is the text again.
     */
    public Map<Integer, LineType> lineTypes() {
        if (takenBack != null && takenBack.version() == view.editor().version()) {
            return takenBack.types();
        }
        return LineTypes.of(view.parsed().content());
    }

    /** The line types of the text a live renaming gave back, and the version of the text then. */
    private record TakenBack(Map<Integer, LineType> types, long version) {
    }

    /** What the last live renaming taken back gave back; null for none. */
    private TakenBack takenBack;

    /**
     * Starts renaming the character {@code name} while its new name is typed ({@link LiveRename}). Empty if the
     * script may not be changed.
     *
     * @param interrupted runs when something else changes the text meanwhile; the renaming is over then
     */
    public Optional<LiveRename> renameLive(String name, Runnable interrupted) {
        Map<Integer, LineType> types = lineTypes();
        String text = editorText();
        return view.editor().tryOut(interrupted)
                .map(trial -> new LiveRename(trial, text, types, Set.of(FountainizerBlock.key(name))));
    }

    /**
     * A character renamed while its new name is typed: each name {@link #show shown} goes into its character lines
     * at once, so the editor, the preview and the takes show it. It is worked out from the text as it was when the
     * renaming began, so the lines stay those of this character, even if a name typed on the way is that of another.
     * <p>
     * Nothing of it is a step to undo. {@link #takeBack()} gives the text back as it was; the new name is then given
     * with {@link #renameCharacters}, as one step with the details and the options.
     */
    public final class LiveRename {

        private final ScriptEditor.Trial trial;
        private final String text;
        private final Map<Integer, LineType> types;
        private final Set<String> keys;

        private LiveRename(ScriptEditor.Trial trial, String text, Map<Integer, LineType> types, Set<String> keys) {
            this.trial = trial;
            this.text = text;
            this.types = types;
            this.keys = keys;
        }

        /** Whether names can still be shown: neither taken back nor interrupted. */
        public boolean isRunning() {
            return trial.isRunning();
        }

        /** Shows {@code name} (as {@link CharacterRenaming#cleaned}, not empty) in the character lines. */
        public void show(String name) {
            if (isRunning()) {
                String renamed = CharacterRenaming.applied(text, CharacterRenaming.edits(text, types, keys, name));
                trial.change(LineDiff.edits(editorText(), renamed));
            }
        }

        /** Gives the text back as it was when the renaming began, and ends it. */
        public void takeBack() {
            boolean wasRunning = trial.isRunning();
            trial.takeBack();
            if (wasRunning) {
                takenBack = new TakenBack(types, view.editor().version());
            }
        }
    }

    /**
     * What each line is, with the id of the type of a parser extension for its lines, from the newest parse (it may
     * be of the text before the last change).
     */
    public Map<Integer, LineTypes.Kind> lineKinds() {
        return LineTypes.kinds(view.parsed().content());
    }

    /** What a click with Strg in the text shows; set by the window the script is in front of. */
    private BiConsumer<Integer, Integer> shortcutClick = (line, column) -> { };

    /** A click with Strg at line and column (from 0) goes to {@code shown} from now on. */
    public void onShortcutClick(BiConsumer<Integer, Integer> shown) {
        shortcutClick = shown;
    }

    /** {@code listener} runs whenever the text has been parsed anew. */
    public void onParsed(Runnable listener) {
        view.onParsed(listener);
    }

    /** Stops the background work of the preview; the document is not used any more. */
    public void close() {
        view.close();
        scope.close();
    }

    /** Where the values of plugins are shown for this script. */
    public Scope scope() {
        return scope;
    }

    /** The text as it was parsed last; there is always one, of the empty text at first. */
    public ParserResult parsed() {
        return view.parsed();
    }

    /** The latest parse with the text it was made of and the version of that text; on the JavaFX thread. */
    public ParsedScript parsedScript() {
        return view.parsedScript();
    }

    private void updateName() {
        String text = text();
        name.set(source != null ? source.title()
                : file != null ? file.getFileName().toString() : placeholderName(view.parsed(), text));
        tabTitle.setText((text.equals(savedText) ? "" : MODIFIED_MARK) + name.get());
        view.useScriptName(scriptName());
    }

    /**
     * The name of the script in the header of the printed pages where it has no title: the name of its file without
     * the extension, the title of its source, or none (null) for a script that was never saved.
     */
    public String scriptName() {
        if (file != null) {
            String fileName = file.getFileName().toString();
            int dot = fileName.lastIndexOf('.');
            return dot > 0 ? fileName.substring(0, dot) : fileName;
        }
        return source != null ? source.title() : null;
    }

    /** The name of a script that was never saved, see {@link PlaceholderName}. */
    public static String placeholderName(ParserResult script, String text) {
        String placeholder = PlaceholderName.of(title(script).orElse(""), text);
        return placeholder.isEmpty() ? Messages.get(MessageKey.DOCUMENT_UNTITLED) : placeholder;
    }

    /** The title of the title page without markup; none if there is none. */
    private static Optional<String> title(ParserResult script) {
        return Optional.ofNullable(script.content().getTitlepageLines().get(LineType.TITLEPAGE_TITLE))
                .map(lines -> lines.stream().map(ScriptDocument::withoutMarkup).collect(Collectors.joining(" ")));
    }

    private static String withoutMarkup(Line line) {
        return line.getRichString().getStylizedTextParts().stream()
                .filter(part -> !part.isComment())
                .map(StylizedTextPart::getText)
                .collect(Collectors.joining());
    }
}
