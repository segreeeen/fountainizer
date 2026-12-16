package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.CharacterDetails;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.component.Color;
import at.felixb.fountainizer.plugin.script.Anchor;
import at.felixb.fountainizer.plugin.script.Change;
import at.felixb.fountainizer.plugin.script.ChangeOrigin;
import at.felixb.fountainizer.plugin.script.ChangeSet;
import at.felixb.fountainizer.plugin.script.CharacterOrder;
import at.felixb.fountainizer.plugin.script.Composition;
import at.felixb.fountainizer.plugin.script.Gravity;
import at.felixb.fountainizer.plugin.script.ManualMark;
import at.felixb.fountainizer.plugin.script.Mark;
import at.felixb.fountainizer.plugin.script.OtherCursor;
import at.felixb.fountainizer.plugin.script.Outline;
import at.felixb.fountainizer.plugin.script.ScriptHandle;
import at.felixb.fountainizer.plugin.script.ScriptOptions;
import at.felixb.fountainizer.plugin.script.Selection;
import at.felixb.fountainizer.plugin.script.Snapshot;
import at.felixb.fountainizer.plugin.script.TextEdit;
import at.felixb.fountainizer.ui.editorui.editor.ProvisionalText;
import at.felixb.fountainizer.ui.editorui.editor.ScriptEditor;
import at.felixb.fountainizer.ui.editorui.editor.Splice;
import at.felixb.fountainizer.ui.editorui.editor.TextAnchor;
import at.felixb.fountainizer.ui.editorui.editor.TextMark;
import at.felixb.fountainizer.ui.editorui.editor.TextMarks;
import at.felixb.fountainizer.ui.editorui.editor.TextSnapshot;
import at.felixb.fountainizer.ui.editorui.editor.UndoHook;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.text.CharacterRenaming;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.ObservableValue;

import java.nio.file.Path;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.StreamSupport;

/**
 * One open script as one plugin sees it. Reading takes what the editor published last; changes
 * are made on the JavaFX thread; results and events go to the plugin's thread.
 */
final class PluginScript implements ScriptHandle {

    private final RunningPlugin plugin;
    private final ScriptDocument document;
    private final ScriptEditor editor;
    private volatile String title;
    private volatile Optional<Path> file;
    private volatile List<CharacterDetails> characterDetails;
    private volatile ScriptOptions scriptOptions;
    private volatile boolean closed;

    /** Made on the JavaFX thread. */
    PluginScript(RunningPlugin plugin, ScriptDocument document) {
        this.plugin = plugin;
        this.document = document;
        this.editor = document.editor();
        this.title = document.nameProperty().get();
        this.file = document.file();
        document.nameProperty().addListener((observable, oldName, name) -> { // also when it is saved under a file
            title = name;
            file = document.file();
        });
        this.characterDetails = List.copyOf(document.characterDetailsProperty().get());
        this.scriptOptions = toPlugin(document.optionsProperty().get());
        document.characterDetailsProperty().addListener((observable, before, details) ->
                characterDetails = List.copyOf(details));
        document.optionsProperty().addListener((observable, before, options) -> scriptOptions = toPlugin(options));
    }

    /** The options as a plugin sees them. */
    static ScriptOptions toPlugin(at.felixb.fountainizer.ui.editorui.print.ScriptOptions options) {
        CharacterOrder sort = switch (options.sort()) {
            case BY_NAME -> CharacterOrder.BY_NAME;
            case BY_TAKES -> CharacterOrder.BY_TAKES;
        };
        return new ScriptOptions(options.titlePage(), options.characterPage(), sort, options.takeNumbers(),
                options.pageNumbers(), options.marks().keySet().stream().findFirst(),
                options.characterDetails(), options.plugins());
    }

    /** The outline as a plugin sees it. */
    static Outline toPlugin(ScriptOutline outline) {
        return new Outline(outline.scenes().stream()
                .map(scene -> new Outline.Scene(scene.number(), scene.line(), scene.heading(),
                        scene.characters().stream().map(ScriptOutline.SceneCharacter::name).toList(),
                        scene.sceneNumber(), scene.written()))
                .toList(),
                outline.characters().stream()
                        .map(character -> new Outline.CharacterEntry(character.name(), character.takeLines()))
                        .toList());
    }

    /** The script was closed; on the JavaFX thread. */
    void closed() {
        closed = true;
    }

    // ---- Reading ----

    @Override
    public String id() {
        return document.id();
    }

    @Override
    public Snapshot snapshot() {
        TextSnapshot published = editor.snapshot();
        return new Snapshot(published.text(), selectionOf(published));
    }

    private static Selection selectionOf(TextSnapshot published) {
        return new Selection(published.version(), published.cursor(), published.selectionStart(),
                published.selectionEnd());
    }

    @Override
    public String title() {
        return title;
    }

    @Override
    public Optional<Path> file() {
        return file;
    }

    @Override
    public String text() {
        return editor.snapshot().text();
    }

    @Override
    public Optional<ParserResult> parsed() {
        return plugin.sources().parsedOf(document).get();
    }

    @Override
    public Outline outline() {
        return parsed().map(result -> toPlugin(ScriptOutline.of(result))).orElse(Outline.EMPTY);
    }

    @Override
    public Optional<Line> lineAt(int position) {
        return parsed().flatMap(result -> lineAt(text(), result, position));
    }

    /** The line of {@code parsed} at {@code position} of {@code text}; empty if it has no line there. */
    static Optional<Line> lineAt(String text, ParserResult parsed, int position) {
        int end = Math.clamp(position, 0, text.length());
        int line = 0;
        for (int i = 0; i < end; i++) { // positions in the text
            if (text.charAt(i) == '\n') {
                line++;
            }
        }
        int wanted = line;
        return StreamSupport.stream(parsed.content().spliterator(), false)
                .filter(parsedLine -> parsedLine.getLineNr() == wanted)
                .findFirst();
    }

    @Override
    public List<CharacterDetails> characterDetails() {
        return characterDetails;
    }

    @Override
    public ScriptOptions scriptOptions() {
        return scriptOptions;
    }

    @Override
    public int cursor() {
        return editor.snapshot().cursor();
    }

    @Override
    public Selection selection() {
        return selectionOf(editor.snapshot());
    }

    @Override
    public boolean isEditable() {
        return document.isEditable();
    }

    @Override
    public boolean isClosed() {
        return closed;
    }

    // ---- Events ----

    @Override
    public Registration onParsed(Consumer<ParserResult> listener) {
        Objects.requireNonNull(listener);
        if (closed) {
            return Registration.NONE;
        }
        AtomicBoolean active = new AtomicBoolean(true);
        Registration following = plugin.sources().parsedOf(document).onChange(parsed -> parsed.ifPresent(result ->
                tell(active, () -> listener.accept(result))));
        return () -> {
            active.set(false);
            following.close();
        };
    }

    @Override
    public Registration onCharacterDetailsChange(Consumer<List<CharacterDetails>> listener) {
        return follow(document.characterDetailsProperty(), List::<CharacterDetails>copyOf, listener);
    }

    @Override
    public Registration onScriptOptionsChange(Consumer<ScriptOptions> listener) {
        return follow(document.optionsProperty(), PluginScript::toPlugin, listener);
    }

    /** Tells {@code listener} each new value of {@code value}, as the plugin sees it, on the plugin's thread. */
    private <T, R> Registration follow(ObservableValue<T> value, Function<T, R> convert,
                                       Consumer<R> listener) {
        Objects.requireNonNull(listener);
        AtomicBoolean active = new AtomicBoolean(true);
        ChangeListener<T> watching = (observable, before, now) -> {
            R told = convert.apply(now);
            tell(active, () -> listener.accept(told));
        };
        return listenOnFx(active, () -> value.addListener(watching), () -> value.removeListener(watching));
    }

    @Override
    public Registration onSelectionChange(Consumer<Selection> listener) {
        Objects.requireNonNull(listener);
        AtomicBoolean active = new AtomicBoolean(true);
        Consumer<TextSnapshot> watching = new Consumer<>() {
            private Selection last;

            @Override
            public void accept(TextSnapshot published) {
                Selection selection = selectionOf(published);
                // told when the positions move; a change behind them leaves them as they are
                if (last == null || last.cursor() != selection.cursor() || last.from() != selection.from()
                        || last.to() != selection.to()) {
                    last = selection;
                    tell(active, () -> listener.accept(selection));
                }
            }
        };
        return listenOnFx(active, () -> editor.onSnapshot(watching), () -> editor.removeSnapshotListener(watching));
    }

    @Override
    public Registration onChange(Consumer<ChangeSet> listener) {
        Objects.requireNonNull(listener);
        AtomicBoolean active = new AtomicBoolean(true);
        Object holder = new Object(); // the version this listener knows, in the editor's history
        Consumer<at.felixb.fountainizer.ui.editorui.editor.ChangeSet> watching = step -> {
            ChangeSet told = toPlugin(step);
            tell(active, () -> {
                listener.accept(told);
                // from now on the plugin knows this version: older steps are no longer kept for it
                Platform.runLater(() -> {
                    if (active.get()) {
                        editor.history().hold(holder, told.version());
                    }
                });
            });
        };
        return listenOnFx(active, () -> {
            editor.history().hold(holder, editor.version());
            editor.onChange(watching);
        }, () -> {
            editor.removeChangeListener(watching);
            editor.history().release(holder);
        });
    }

    private static ChangeSet toPlugin(at.felixb.fountainizer.ui.editorui.editor.ChangeSet step) {
        List<Change> changes = step.changes().stream()
                .map(change -> new Change(change.from(), change.removedLength(), change.inserted()))
                .toList();
        return new ChangeSet(step.version(), changes, toPlugin(step.origin()), step.pluginId());
    }

    /**
     * What a plugin is told of where a change came from: what the editor writes when saving, and what it tries out
     * (a character renamed while the name is typed), are its own actions.
     */
    private static ChangeOrigin toPlugin(at.felixb.fountainizer.ui.editorui.editor.ChangeOrigin origin) {
        return switch (origin) {
            case SAVE, TRIAL -> ChangeOrigin.TYPED;
            default -> ChangeOrigin.valueOf(origin.name());
        };
    }

    /** Runs {@code event} on the plugin's thread, unless its listener was removed or the script closed meanwhile. */
    private void tell(AtomicBoolean active, Runnable event) {
        plugin.thread().execute(() -> {
            if (active.get() && !closed) {
                event.run();
            }
        });
    }

    /** Adds a listener on the JavaFX thread; the registration removes it there. */
    private Registration listenOnFx(AtomicBoolean active, Runnable adding, Runnable removing) {
        if (closed) {
            return Registration.NONE;
        }
        Platform.runLater(() -> {
            if (active.get() && !closed) {
                adding.run();
            }
        });
        return () -> {
            if (active.getAndSet(false)) {
                Platform.runLater(removing);
            }
        };
    }

    // ---- Changing ----

    @Override
    public CompletableFuture<Void> select(long version, int from, int to) {
        return onFx(() -> null, () -> {
            int start = map(from, version, from == to ? Gravity.LEFT : Gravity.RIGHT);
            int end = from == to ? start : Math.max(start, map(to, version, Gravity.LEFT));
            editor.select(start, end);
            return null;
        });
    }

    private int map(int position, long version, Gravity gravity) {
        return editor.history().map(position, version, editorGravity(gravity))
                .orElseThrow(() -> new IllegalArgumentException("Version " + version + " is too old"));
    }

    private static at.felixb.fountainizer.ui.editorui.editor.Gravity editorGravity(Gravity gravity) {
        return at.felixb.fountainizer.ui.editorui.editor.Gravity.valueOf(gravity.name());
    }

    @Override
    public CompletableFuture<Boolean> edit(long version, List<TextEdit> edits) {
        return edit(version, edits, () -> { }, () -> { });
    }

    @Override
    public CompletableFuture<Boolean> edit(long version, List<TextEdit> edits, Runnable undone, Runnable redone) {
        List<TextEdit> given = List.copyOf(edits);
        Objects.requireNonNull(undone);
        Objects.requireNonNull(redone);
        return onFx(() -> false, () -> {
            if (!editor.isEditable() || editor.version() != version) {
                return false; // read only, or the user typed meanwhile: the plugin reads again
            }
            int length = editor.getText().length();
            int end = 0;
            for (TextEdit edit : given) {
                if (edit.from() < end || edit.to() > length) {
                    throw new IllegalArgumentException("The edits must be in the order of the text, not overlapping"
                            + " and within it: " + given);
                }
                end = edit.to();
            }
            List<CharacterRenaming.Edit> made = given.stream()
                    .map(edit -> new CharacterRenaming.Edit(edit.from(), edit.to(), edit.text()))
                    .toList();
            UndoHook hook = new UndoHook(() -> plugin.thread().execute(undone),
                    () -> plugin.thread().execute(redone));
            editor.changing(at.felixb.fountainizer.ui.editorui.editor.ChangeOrigin.PLUGIN, Optional.of(plugin.info().id()),
                    () -> editor.edit(made, hook));
            return true;
        });
    }

    @Override
    public CompletableFuture<Boolean> insertAtCursor(String text) {
        Objects.requireNonNull(text);
        return onFx(() -> false, () -> editor.insertAtCursor(text,
                at.felixb.fountainizer.ui.editorui.editor.ChangeOrigin.PLUGIN, Optional.of(plugin.info().id())));
    }

    @Override
    public Composition compose() {
        PluginComposition composition = new PluginComposition();
        Platform.runLater(() -> {
            if (closed) {
                composition.cancelled();
                return;
            }
            ProvisionalText shown = editor.compose();
            shown.onCancelled(composition::cancelled);
            composition.shown = shown;
        });
        return composition;
    }

    /**
     * Provisional text as the plugin sees it. Its calls go to the JavaFX thread one after the other, so an update
     * right after {@link #compose()} finds the text shown.
     */
    private final class PluginComposition implements Composition {

        /** Set on the JavaFX thread once it is shown. */
        private ProvisionalText shown;
        private volatile boolean active = true;
        private final List<Runnable> cancelListeners = new CopyOnWriteArrayList<>();

        @Override
        public void update(String text) {
            Objects.requireNonNull(text);
            Platform.runLater(() -> {
                if (shown != null) {
                    shown.update(text);
                }
            });
        }

        @Override
        public CompletableFuture<Boolean> commit(String text) {
            Objects.requireNonNull(text);
            active = false;
            return onFx(() -> false, () -> shown != null && shown.commit(text,
                    at.felixb.fountainizer.ui.editorui.editor.ChangeOrigin.PLUGIN, Optional.of(plugin.info().id())));
        }

        @Override
        public void cancel() {
            Platform.runLater(() -> {
                if (shown != null) {
                    shown.cancel(); // tells cancelled()
                }
            });
        }

        @Override
        public Registration onCancelled(Runnable listener) {
            Objects.requireNonNull(listener);
            cancelListeners.add(listener);
            return () -> cancelListeners.remove(listener);
        }

        @Override
        public boolean isActive() {
            return active;
        }

        /** It was cancelled; on the JavaFX thread. */
        void cancelled() {
            active = false;
            cancelListeners.forEach(listener -> plugin.thread().execute(listener));
        }
    }

    @Override
    public CompletableFuture<Void> setCharacterDetails(CharacterDetails details) {
        Objects.requireNonNull(details);
        return onFx(() -> null, () -> {
            document.noteCharacterDetails(at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes.of(details));
            return null;
        });
    }

    @Override
    public void setEditable(boolean editable) {
        Platform.runLater(() -> {
            if (!closed) {
                document.setEditable(plugin, editable);
            }
        });
    }

    @Override
    public CompletableFuture<Void> applyRemote(long version, List<Change> changes) {
        List<Splice> given = changes.stream()
                .map(change -> new Splice(change.from(), change.removedLength(), change.inserted()))
                .toList();
        return onFx(() -> null, () -> {
            editor.applyRemote(version, given, Optional.of(plugin.info().id()));
            return null;
        });
    }

    @Override
    public CompletableFuture<Void> replaceAll(String text) {
        Objects.requireNonNull(text);
        return onFx(() -> null, () -> {
            editor.setText(text, Optional.of(plugin.info().id()));
            return null;
        });
    }

    @Override
    public CompletableFuture<Anchor> createAnchor(long version, int position, Gravity gravity) {
        Objects.requireNonNull(gravity);
        return onFx(() -> {
            throw new IllegalStateException("The script is closed");
        }, () -> new PluginAnchor(editor.createAnchor(version, position, editorGravity(gravity)), gravity));
    }

    @Override
    public CompletableFuture<OtherCursor> addCursor(long version, int position, String name, Color color) {
        Objects.requireNonNull(name);
        Objects.requireNonNull(color);
        return onFx(() -> {
            throw new IllegalStateException("The script is closed");
        }, () -> new PluginCursor(editor.addCursor(version, position, name, css(color))));
    }

    @Override
    public CompletableFuture<ManualMark> addMark(long version, Mark mark) {
        Objects.requireNonNull(mark);
        TextMark shown = PluginMarkers.textMark(mark);
        return onFx(() -> {
            throw new IllegalStateException("The script is closed");
        }, () -> {
            TextMarks marks = editor.addMarks();
            try {
                marks.show(version, List.of(shown));
            } catch (RuntimeException e) {
                marks.close();
                throw e;
            }
            return new PluginManualMark(marks);
        });
    }

    /** A mark set by hand, as a plugin sees it. */
    private static final class PluginManualMark implements ManualMark {

        private final TextMarks marks;
        private final TextMarks.Placed placed;
        private volatile boolean closed;

        PluginManualMark(TextMarks marks) {
            this.marks = marks;
            this.placed = marks.placed().getFirst();
        }

        @Override
        public int from() {
            return placed.from().position();
        }

        @Override
        public int to() {
            return Math.max(placed.from().position(), placed.to().position());
        }

        @Override
        public void close() {
            if (!closed) {
                closed = true;
                Platform.runLater(marks::close);
            }
        }

        @Override
        public boolean isClosed() {
            return closed || marks.isClosed();
        }
    }

    /** {@code color} for CSS: a color of the palette by its name there, so it follows the palette. */
    static String css(Color color) {
        return color.paletteRole().map(role -> "-fe-" + role).orElse(color.toString());
    }

    /** The cursor of another person, as a plugin sees it. */
    private final class PluginCursor implements OtherCursor {

        private final at.felixb.fountainizer.ui.editorui.editor.OtherCursor shown;

        PluginCursor(at.felixb.fountainizer.ui.editorui.editor.OtherCursor shown) {
            this.shown = shown;
        }

        @Override
        public CompletableFuture<Void> move(long version, int position) {
            return onFx(() -> {
                throw new IllegalStateException("The script is closed");
            }, () -> {
                shown.move(version, position);
                return null;
            });
        }

        @Override
        public int position() {
            return shown.position();
        }

        @Override
        public void close() {
            Platform.runLater(shown::close);
        }

        @Override
        public boolean isClosed() {
            return shown.isClosed();
        }
    }

    /** An anchor of the editor, as a plugin sees it. */
    private record PluginAnchor(TextAnchor anchor, Gravity gravity) implements Anchor {

        @Override
        public int position() {
            return anchor.position();
        }

        @Override
        public void close() {
            anchor.release();
        }

        @Override
        public boolean isClosed() {
            return anchor.isReleased();
        }
    }

    /**
     * Runs {@code work} on the JavaFX thread, or {@code whenClosed} once the script is closed, and completes the
     * result on the plugin's thread; what they throw fails it.
     */
    private <T> CompletableFuture<T> onFx(Supplier<T> whenClosed, Supplier<T> work) {
        CompletableFuture<T> result = new CompletableFuture<>();
        Platform.runLater(() -> {
            T value = null;
            RuntimeException failure = null;
            try {
                value = closed ? whenClosed.get() : work.get();
            } catch (RuntimeException e) {
                failure = e;
            }
            T made = value;
            RuntimeException failed = failure;
            plugin.thread().execute(() -> {
                if (failed != null) {
                    result.completeExceptionally(failed);
                } else {
                    result.complete(made);
                }
            });
        });
        return result;
    }
}
