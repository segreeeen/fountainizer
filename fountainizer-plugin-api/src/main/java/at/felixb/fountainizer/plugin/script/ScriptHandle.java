package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.CharacterDetails;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.component.Color;

import java.nio.file.Path;
import java.util.List;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.function.Consumer;

/**
 * One open script.
 * <p>
 * Reading works from any thread and gives what the editor published last. Events come on the plugin's thread, with
 * the data of the moment of the event. Changes go from any thread; what has a result returns a
 * {@link CompletableFuture}, completed on the plugin's thread.
 * <p>
 * Every position given to the editor names the version of the text it is in, as the plugin gets the changes a
 * little after the editor: the editor moves it through everything since. The editor keeps its changes from the
 * version it last told the plugin with {@link #onChange}, and the latest few in any case; an older version is
 * refused. Once the script is closed, every call does nothing.
 */
public interface ScriptHandle {

    /** Stays the same as long as the script is open. */
    String id();

    /** The text, its version, the cursor and the selection, read together. */
    Snapshot snapshot();

    /** The title in the tab. */
    String title();

    /** The file, if the script has one. */
    Optional<Path> file();

    /** The whole text, as in the editor. */
    String text();

    /** The last result of the parser, parsed in the background; empty before the first. */
    Optional<ParserResult> parsed();

    /** {@code listener} gets each new parser result. */
    Registration onParsed(Consumer<ParserResult> listener);

    /** The scenes and characters of the last result of the parser; {@link Outline#EMPTY} before the first. */
    Outline outline();

    /**
     * The line of the last result of the parser at {@code position} of the current text: its type
     * ({@link Line#getLineType()}), and for a type of a parser extension that type ({@link Line#getCustomType()}).
     * Empty before the first result, and for a line the last result does not have yet: right after a change, the
     * parse of it may still be on its way.
     */
    Optional<Line> lineAt(int position);

    /**
     * What is noted about the characters of the script (gender, traits, background, names that are not typos of
     * them), in the order the script keeps them; characters without notes are not in the list.
     */
    List<CharacterDetails> characterDetails();

    /**
     * Notes {@code details} for its character, in place of what was noted about it; empty details take the notes
     * away. The script counts as changed. As when the details are edited in the editor, undo does not take it back.
     */
    CompletableFuture<Void> setCharacterDetails(CharacterDetails details);

    /** {@code listener} gets the details of all characters whenever they change. */
    Registration onCharacterDetailsChange(Consumer<List<CharacterDetails>> listener);

    /** The options of the script: what its print contains and which plugins it uses. */
    ScriptOptions scriptOptions();

    /** {@code listener} gets the options of the script whenever they change. */
    Registration onScriptOptionsChange(Consumer<ScriptOptions> listener);

    /** The position of the cursor in the text. */
    int cursor();

    /** The cursor and the selection, with the version of the text their positions are in. */
    Selection selection();

    /** {@code listener} gets the cursor and the selection whenever they move. */
    Registration onSelectionChange(Consumer<Selection> listener);

    /**
     * Selects the text from {@code from} to {@code to} (both equal: puts the cursor there), positions in the text of
     * {@code version}; fails if that version is too old.
     */
    CompletableFuture<Void> select(long version, int from, int to);

    // ---- Changing the text ----

    /**
     * Makes {@code edits}, in the order of the text and not overlapping, as one step for undo, like the actions of
     * the toolbar. The positions are in the text of {@code version}: if the text has changed since, because the user
     * typed meanwhile, nothing is changed and the result is false; then read again and try anew. False also if the
     * script may not be edited ({@link #setEditable}).
     */
    CompletableFuture<Boolean> edit(long version, List<TextEdit> edits);

    /** {@link #edit(long, List)} with the edits given one by one. */
    default CompletableFuture<Boolean> edit(long version, TextEdit... edits) {
        return edit(version, List.of(edits));
    }

    /**
     * {@link #edit(long, List)}, and when the step is undone or done again, {@code undone} or {@code redone} runs on
     * the plugin's thread, such as for data of the plugin that goes with the text.
     */
    CompletableFuture<Boolean> edit(long version, List<TextEdit> edits, Runnable undone, Runnable redone);

    /**
     * Replaces the selection by {@code text}, or inserts it at the cursor, as one step for undo; the cursor is behind
     * it then. False if the script may not be edited.
     */
    CompletableFuture<Boolean> insertAtCursor(String text);

    /**
     * Starts provisional text at the cursor, such as for dictation; see {@link Composition}. One shown
     * before, also by another plugin, is cancelled.
     */
    Composition compose();

    /** Whether the user and plugins may change the text; see {@link #setEditable}. */
    boolean isEditable();

    /**
     * {@code false}: the script can only be read, such as for watchers of a shared session or while it is not
     * connected; the tab shows it. It stays so while any plugin wants it so. Changes from elsewhere
     * ({@link #applyRemote}) still come in.
     */
    void setEditable(boolean editable);

    // ---- Every change, its origin, changes from elsewhere and anchors ----

    /**
     * {@code listener} gets every change of the text, in order, each exactly once: typing, pasting, the toolbar,
     * renaming, undo, plugins, all of them. The changes of one step come together.
     */
    Registration onChange(Consumer<ChangeSet> listener);

    /**
     * Brings in changes from elsewhere, such as those of other people in a shared session: made on the text of
     * {@code version}, one after the other. They are moved through what happened since; they are no step for undo,
     * and the history, the cursor, the selection and the anchors are moved through them. They come in also when the
     * script may not be edited. Fails if the version is too old or a change does not fit its text.
     */
    CompletableFuture<Void> applyRemote(long version, List<Change> changes);

    /** Replaces the whole text without history (origin {@link ChangeOrigin#LOAD}), such as when joining a session. */
    CompletableFuture<Void> replaceAll(String text);

    /**
     * A place that moves with the text, at {@code position} of the text of {@code version}; fails if that version is
     * too old or the position is not in its text.
     */
    CompletableFuture<Anchor> createAnchor(long version, int position, Gravity gravity);

    /**
     * Shows the cursor of another person at {@code position} of the text of {@code version}, in
     * {@code color} with a tag with {@code name}; see {@link OtherCursor}. Fails if that version is too old or the
     * position is not in its text.
     */
    CompletableFuture<OtherCursor> addCursor(long version, int position, String name, Color color);

    /**
     * Draws {@code mark} into the text, with its positions in the text of {@code version}; see {@link ManualMark}.
     * For marks that follow the text as it is parsed, a {@link at.felixb.fountainizer.plugin.parsing.Marker} fits
     * better. Fails if that version is too old or the mark goes beyond the end of its text.
     */
    CompletableFuture<ManualMark> addMark(long version, Mark mark);

    /** Whether the script is closed; then every call does nothing. */
    boolean isClosed();
}
