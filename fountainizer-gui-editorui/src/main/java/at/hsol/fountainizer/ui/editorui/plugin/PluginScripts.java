package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.Value;
import at.hsol.fountainizer.plugin.internal.Scope;
import at.hsol.fountainizer.plugin.internal.ScopedSource;
import at.hsol.fountainizer.plugin.internal.Values;
import at.hsol.fountainizer.plugin.script.ScriptHandle;
import at.hsol.fountainizer.plugin.script.Scripts;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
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
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Consumer;

/**
 * The open scripts as one plugin sees them (plugin spec, 8.1): a {@link PluginScript} for each, made when the editor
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
