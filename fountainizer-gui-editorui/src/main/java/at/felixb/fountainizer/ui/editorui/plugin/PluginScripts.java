package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.plugin.internal.ScopedSource;
import at.felixb.fountainizer.plugin.internal.Values;
import at.felixb.fountainizer.plugin.script.DocumentSource;
import at.felixb.fountainizer.plugin.script.SaveResult;
import at.felixb.fountainizer.plugin.script.ScriptHandle;
import at.felixb.fountainizer.plugin.script.Scripts;
import at.felixb.fountainizer.plugin.script.SourceRestorer;
import at.felixb.fountainizer.plugin.script.TabMark;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.script.ScriptSource;
import javafx.application.Platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The open scripts as one plugin sees them: a {@link PluginScript} for each, made when the editor
 * opens it or when it is first asked for, and the events of opening and closing.
 */
final class PluginScripts implements Scripts {

    private final RunningPlugin plugin;
    /** The open scripts, in the order they were opened. */
    private final Map<ScriptDocument, PluginScript> open = new LinkedHashMap<>();
    /** The scripts that are closed: nothing is made for them any more. */
    private final Set<ScriptDocument> closed = Collections.newSetFromMap(new WeakHashMap<>());
    private final List<Consumer<ScriptHandle>> openedListeners = new CopyOnWriteArrayList<>();
    private final List<Consumer<ScriptHandle>> closedListeners = new CopyOnWriteArrayList<>();
    private final Value<Optional<ScriptHandle>> selectedScript;
    private final Value<Optional<ParserResult>> selectedParserResult;

    PluginScripts(RunningPlugin plugin, Value<Optional<ParserResult>> selectedParserResult) {
        this.plugin = plugin;
        this.selectedParserResult = selectedParserResult;
        this.selectedScript = Values.scoped(plugin.thread(), Scope.GLOBAL, scope -> {
            ScopedSource<Optional<ScriptDocument>> documents = plugin.sources().selectedDocument(scope);
            return publish -> documents.start(document -> publish.accept(document.flatMap(this::handleOf)));
        });
    }

    // ---- Told by the editor, on the JavaFX thread ----

    /** {@code document} was opened; the plugin's listeners are told, if {@code tell}. */
    void opened(ScriptDocument document, boolean tell) {
        handleOf(document).ifPresent(script -> {
            if (tell) {
                openedListeners.forEach(listener -> plugin.thread().execute(() -> listener.accept(script)));
            }
        });
    }

    void closed(ScriptDocument document) {
        PluginScript script;
        synchronized (open) {
            script = open.remove(document);
            closed.add(document);
        }
        if (script != null) {
            script.closed();
            closedListeners.forEach(listener -> plugin.thread().execute(() -> listener.accept(script)));
        }
    }

    /**
     * The plugin's handle of {@code document}, made the first time on the JavaFX thread: the selected script is asked
     * for while the document is made. None once it is closed, nor if it is not made yet off the JavaFX thread.
     */
    private Optional<ScriptHandle> handleOf(ScriptDocument document) {
        synchronized (open) {
            if (closed.contains(document)) {
                return Optional.empty();
            }
            PluginScript script = open.get(document);
            if (script == null && Platform.isFxApplicationThread()) {
                script = new PluginScript(plugin, document);
                open.put(document, script);
            }
            return Optional.ofNullable(script);
        }
    }

    // ---- For the plugin, from any thread ----

    @Override
    public List<ScriptHandle> all() {
        synchronized (open) {
            return List.copyOf(new ArrayList<>(open.values()));
        }
    }

    @Override
    public Optional<ScriptHandle> focused() {
        return selectedScript.get();
    }

    @Override
    public Value<Optional<ScriptHandle>> selectedScript() {
        return selectedScript;
    }

    @Override
    public Value<Optional<ParserResult>> selectedParserResult() {
        return selectedParserResult;
    }

    @Override
    public Registration onOpened(Consumer<ScriptHandle> listener) {
        return listen(openedListeners, listener);
    }

    @Override
    public Registration onClosed(Consumer<ScriptHandle> listener) {
        return listen(closedListeners, listener);
    }

    @Override
    public CompletableFuture<ScriptHandle> open(DocumentSource source) {
        Objects.requireNonNull(source);
        CompletableFuture<ScriptHandle> result = new CompletableFuture<>();
        Read read;
        try {
            read = Read.of(source);
        } catch (RuntimeException e) {
            result.completeExceptionally(e);
            return result;
        }
        Platform.runLater(() -> {
            Optional<ScriptHandle> script;
            try {
                script = plugin.host().openSource(scriptSource(source, read), read.text()).flatMap(this::handleOf);
            } catch (RuntimeException e) {
                plugin.thread().execute(() -> result.completeExceptionally(e));
                return;
            }
            plugin.thread().execute(() -> script.ifPresentOrElse(result::complete,
                    () -> result.completeExceptionally(new IllegalStateException("There is no window to open it in"))));
        });
        return result;
    }

    @Override
    public Registration restoreWith(SourceRestorer restorer) {
        Objects.requireNonNull(restorer);
        AtomicBoolean active = new AtomicBoolean(true);
        Platform.runLater(() -> {
            List<ScriptDocument> documents;
            synchronized (open) {
                documents = List.copyOf(open.keySet());
            }
            for (ScriptDocument document : documents) {
                document.sourceReference()
                        .filter(reference -> reference.pluginId().equals(plugin.info().id()))
                        .filter(reference -> document.source().isEmpty())
                        .ifPresent(reference -> plugin.thread().execute(() -> {
                            if (active.get()) {
                                reopen(restorer, document, reference.key());
                            }
                        }));
            }
        });
        return () -> active.set(false);
    }

    /** Asks {@code restorer} for the source of {@code document}; on the plugin's thread. */
    private void reopen(SourceRestorer restorer, ScriptDocument document, String key) {
        try {
            restorer.reopen(key).ifPresent(source -> {
                Read read = Read.of(source);
                if (!read.key().equals(key)) {
                    throw new IllegalArgumentException("The restorer gave a source with the key " + read.key()
                            + " for " + key);
                }
                Platform.runLater(() -> {
                    synchronized (open) {
                        if (closed.contains(document)) {
                            return;
                        }
                    }
                    document.sourceReopened(scriptSource(source, read), read.text());
                });
            });
        } catch (RuntimeException e) {
            plugin.failed(e);
        }
    }

    /** What the editor needs of a plugin's source, read at once on the caller's thread. */
    private record Read(String key, String title, String text, Optional<TabMark> mark) {

        static Read of(DocumentSource source) {
            return new Read(Objects.requireNonNull(source.key(), "key"),
                    Objects.requireNonNull(source.title(), "title"), Objects.requireNonNull(source.text(), "text"),
                    Objects.requireNonNull(source.mark(), "mark"));
        }
    }

    /** The source as the editor keeps it; on the JavaFX thread, where the mark is drawn. */
    private ScriptSource scriptSource(DocumentSource source, Read read) {
        return new ScriptSource(plugin.info().id(), read.key(), read.title(),
                read.mark().map(mark -> ComponentNodes.draw(mark.icon())), read.mark().map(TabMark::tooltip),
                text -> save(source, text));
    }

    /** Lets the source save {@code text} on the plugin's thread. */
    private CompletableFuture<ScriptSource.SaveResult> save(DocumentSource source, String text) {
        CompletableFuture<ScriptSource.SaveResult> result = new CompletableFuture<>();
        plugin.thread().execute(() -> {
            try {
                source.save(text).whenComplete((answer, error) -> {
                    if (error != null) {
                        result.completeExceptionally(error);
                    } else if (answer == null) {
                        result.completeExceptionally(new IllegalStateException("The source gave no answer"));
                    } else {
                        result.complete(answer == SaveResult.DONE ? ScriptSource.SaveResult.SAVED
                                : ScriptSource.SaveResult.SAVE_AS);
                    }
                });
            } catch (RuntimeException e) {
                result.completeExceptionally(e);
            }
        });
        return result;
    }

    private static Registration listen(List<Consumer<ScriptHandle>> listeners, Consumer<ScriptHandle> listener) {
        Objects.requireNonNull(listener);
        AtomicBoolean active = new AtomicBoolean(true);
        Consumer<ScriptHandle> told = script -> {
            if (active.get()) {
                listener.accept(script);
            }
        };
        listeners.add(told);
        return () -> {
            active.set(false);
            listeners.remove(told);
        };
    }
}
