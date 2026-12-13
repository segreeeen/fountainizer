package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.Registration;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.action.ActionContext;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.plugin.internal.ScopedSource;
import at.felixb.fountainizer.plugin.internal.Values;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.window.EditorWindow;
import javafx.scene.control.Tab;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * What the editor publishes for plugins: the window in front, the script selected in each window,
 * and the last parser result of each script. The editor sets it on the JavaFX thread; plugins read it from any thread
 * and get what was published last.
 * <p>
 * From it come the sources of the plugins' values in each {@link Scope}: a window, the bar under the editor of one
 * script, or the window in front ({@link Scope#GLOBAL}). What belongs to a window is followed in the window's scope,
 * and so goes with the window.
 */
final class EditorSources {

    /** For the editor's own computations: they only look things up, so they run where the change comes. */
    private static final Executor AT_ONCE = Runnable::run;
    private static final ActionContext NO_SCRIPT = new Context(false, Optional.empty());
    private static final Value<Optional<ParserResult>> NOT_PARSED = Values.constant(Optional.empty());

    private final Variable<Optional<EditorWindow>> front = Values.variable(AT_ONCE, Optional.empty());
    /** The values of each window, made when they are first asked for: that can be before the window is added. */
    private final Map<EditorWindow, OfWindow> windows = new HashMap<>();
    /** The windows that are closed: nothing is made for them any more. */
    private final Set<EditorWindow> closedWindows = Collections.newSetFromMap(new WeakHashMap<>());
    /**
     * The last parser result of every open script, made when it is first asked for: the bar under the editor asks
     * while the script is made, before it is added. Empty only until then.
     */
    private final Map<ScriptDocument, Variable<Optional<ParserResult>>> scripts = new HashMap<>();
    /** The scripts that are closed: nothing is made for them any more. */
    private final Set<ScriptDocument> closedScripts = Collections.newSetFromMap(new WeakHashMap<>());

    /** What an action is started for. */
    private record Context(boolean hasScript, Optional<ParserResult> parsedScript) implements ActionContext {
    }

    /** The values of one window: the script selected in it, and its values. */
    private record OfWindow(Variable<Optional<ScriptDocument>> selected, Value<Optional<ParserResult>> parsed,
                            Value<ActionContext> context) {
    }

    /** What an action gets for a parser result: no script if there is none. */
    private static ActionContext context(Optional<ParserResult> parsed) {
        return parsed.isPresent() ? new Context(true, parsed) : NO_SCRIPT;
    }

    // ---- Published by the editor, on the JavaFX thread ----

    /**
     * From now on the values of {@code window} follow the script selected in it. The window may have asked for them
     * already, while it was made: its menus are built before it is added.
     */
    void windowAdded(EditorWindow window) {
        ofWindow(window).ifPresent(values -> {
            values.selected().set(selectedIn(window));
            window.tabPane().getSelectionModel().selectedItemProperty().addListener((observable, oldTab, tab) ->
                    values.selected().set(Optional.ofNullable(tab).map(ScriptDocument::of)));
        });
    }

    void windowClosed(EditorWindow window) {
        synchronized (windows) {
            windows.remove(window);
            closedWindows.add(window);
        }
        if (front.get().filter(window::equals).isPresent()) {
            front.set(Optional.empty()); // until another window comes to the front
        }
    }

    void frontChanged(EditorWindow window) {
        if (ofWindow(window).isPresent()) {
            front.set(Optional.of(window));
        }
    }

    /** From now on the parser result of {@code document} follows its text. */
    void documentAdded(ScriptDocument document) {
        Variable<Optional<ParserResult>> parsed = parsedVariable(document);
        if (parsed != null) {
            parsed.set(Optional.of(document.parsed()));
            document.onParsed(() -> parsed.set(Optional.of(document.parsed())));
        }
    }

    void documentClosed(ScriptDocument document) {
        synchronized (scripts) {
            scripts.remove(document);
            closedScripts.add(document);
        }
    }

    /** The window in front; before one has come to the front, any window; empty without one. */
    Optional<EditorWindow> frontWindow() {
        Optional<EditorWindow> inFront = front.get(); // outside the lock: following the front takes them the other way
        if (inFront.isPresent()) {
            return inFront;
        }
        synchronized (windows) {
            return windows.keySet().stream().findFirst();
        }
    }

    private static Optional<ScriptDocument> selectedIn(EditorWindow window) {
        Tab tab = window.tabPane().getSelectionModel().getSelectedItem();
        return Optional.ofNullable(tab).map(ScriptDocument::of);
    }

    /** The values of {@code window}, made the first time; none once it is closed. On any thread. */
    private Optional<OfWindow> ofWindow(EditorWindow window) {
        synchronized (windows) {
            if (closedWindows.contains(window)) {
                return Optional.empty();
            }
            return Optional.of(windows.computeIfAbsent(window, made -> {
                Variable<Optional<ScriptDocument>> selected = Values.variable(AT_ONCE, Optional.empty());
                Value<Optional<ParserResult>> parsed = selected.flatMap(document -> document.map(this::parsedOf)
                        .orElse(NOT_PARSED));
                return new OfWindow(selected, parsed, parsed.map(EditorSources::context));
            }));
        }
    }

    /** The parser result of {@code document}; none once it is closed. On any thread. */
    Value<Optional<ParserResult>> parsedOf(ScriptDocument document) {
        Variable<Optional<ParserResult>> parsed = parsedVariable(document);
        return parsed != null ? parsed : NOT_PARSED;
    }

    /** Where the parser result of {@code document} is kept, made the first time; null once it is closed. */
    private Variable<Optional<ParserResult>> parsedVariable(ScriptDocument document) {
        synchronized (scripts) {
            if (closedScripts.contains(document)) {
                return null;
            }
            return scripts.computeIfAbsent(document, made -> Values.variable(AT_ONCE, Optional.empty()));
        }
    }

    // ---- Read by plugins, from any thread ----

    /** The parser result of the script selected in the place of {@code scope}. */
    ScopedSource<Optional<ParserResult>> selectedParserResult(Scope scope) {
        return follow(scope, OfWindow::parsed, parsed -> parsed, Optional.empty());
    }

    /** The script selected in the place of {@code scope}: for a script, itself. */
    ScopedSource<Optional<ScriptDocument>> selectedDocument(Scope scope) {
        if (scope.context() instanceof ScriptDocument document) {
            return publish -> {
                publish.accept(Optional.of(document));
                return Registration.NONE;
            };
        }
        return follow(scope, OfWindow::selected, parsed -> Optional.empty(), Optional.empty());
    }

    /** What an action is started for in the place of {@code scope}. */
    ScopedSource<ActionContext> actionContext(Scope scope) {
        return follow(scope, OfWindow::context, EditorSources::context, NO_SCRIPT);
    }

    /** What an action started now for {@code document} gets; nothing of a script without one. On any thread. */
    ActionContext contextNow(Optional<ScriptDocument> document) {
        return context(document.flatMap(script -> parsedOf(script).get()));
    }

    /**
     * The value for the place of {@code scope}: for a window, the one of its selected script; for a script, the one
     * made from its parser result; else the one of the window in front, switching when another window comes to the
     * front.
     */
    private <T> ScopedSource<T> follow(Scope scope, Function<OfWindow, Value<T>> inWindow,
                                       Function<Optional<ParserResult>, T> ofScript, T without) {
        if (scope.context() instanceof EditorWindow window) {
            return publish -> followIn(window, inWindow, publish, without);
        }
        if (scope.context() instanceof ScriptDocument document) {
            return publish -> scope.live(parsedOf(document))
                    .listen(true, parsed -> publish.accept(ofScript.apply(parsed)));
        }
        return publish -> {
            AtomicReference<Registration> followed = new AtomicReference<>(Registration.NONE);
            Registration switching = Scope.GLOBAL.live(front).listen(true, window -> {
                Registration next = window.map(shown -> followIn(shown, inWindow, publish, without))
                        .orElseGet(() -> {
                            publish.accept(without);
                            return Registration.NONE;
                        });
                followed.getAndSet(next).close();
            });
            return () -> {
                switching.close();
                followed.getAndSet(Registration.NONE).close();
            };
        };
    }

    /** Follows the value of {@code window} in its scope; {@code without} once the window is closed. */
    private <T> Registration followIn(EditorWindow window, Function<OfWindow, Value<T>> inWindow,
                                      Consumer<? super T> publish, T without) {
        Optional<OfWindow> values = ofWindow(window);
        if (values.isEmpty()) {
            publish.accept(without);
            return Registration.NONE;
        }
        try {
            return window.scope().live(inWindow.apply(values.get())).listen(true, publish);
        } catch (IllegalStateException closed) { // the window closed just now
            publish.accept(without);
            return Registration.NONE;
        }
    }
}
