package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.parsing.Marker;
import at.felixb.fountainizer.plugin.script.Mark;
import at.felixb.fountainizer.plugin.script.MarkStyle;
import at.felixb.fountainizer.ui.editorui.editor.TextMark;
import at.felixb.fountainizer.ui.editorui.editor.TextMarkStyle;
import at.felixb.fountainizer.ui.editorui.editor.TextMarks;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.script.ParsedScript;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import javafx.application.Platform;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.Executor;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;

/**
 * The markers of one plugin: each runs on the plugin's thread after every parse of an open script, and its marks are
 * shown in that script in place of the ones it gave before. If the plugin's thread is busy, a marker skips the
 * parses it has not got to yet and runs with the newest one. The documents and the markers are kept on the JavaFX
 * thread.
 */
final class PluginMarkers {

    private final Executor thread;
    private final Consumer<Throwable> failed;
    private final List<ScriptDocument> documents = new ArrayList<>();
    private final List<Running> markers = new ArrayList<>();

    /**
     * @param thread the plugin's thread, where the markers run
     * @param failed told, on any thread, when a marker throws or gives wrong marks and is switched off
     */
    PluginMarkers(Executor thread, Consumer<Throwable> failed) {
        this.thread = thread;
        this.failed = failed;
    }

    /** Adds {@code marker}; it runs at once for the open scripts. From any thread; the registration takes it away. */
    Registration add(Marker marker) {
        Running running = new Running(Objects.requireNonNull(marker));
        Platform.runLater(() -> {
            if (running.active) {
                markers.add(running);
                documents.forEach(running::parsed);
            }
        });
        return () -> Platform.runLater(running::stop);
    }

    /** The markers that run now, in the order they were added. On the JavaFX thread. */
    List<Marker> active() {
        return markers.stream().map(running -> running.marker).toList();
    }

    // ---- Told by the editor, on the JavaFX thread ----

    /** {@code document} was opened: the markers run for it after every parse, and at once. */
    void opened(ScriptDocument document) {
        documents.add(document);
        document.onParsed(() -> {
            if (documents.contains(document)) {
                List.copyOf(markers).forEach(marker -> marker.parsed(document));
            }
        });
        List.copyOf(markers).forEach(marker -> marker.parsed(document));
    }

    void closed(ScriptDocument document) {
        documents.remove(document);
        markers.forEach(marker -> marker.forget(document));
    }

    /** A plugin's mark as the editor shows it. */
    static TextMark textMark(Mark mark) {
        return new TextMark(mark.from(), mark.to(), textMarkStyle(mark.style()), mark.tooltip());
    }

    static TextMarkStyle textMarkStyle(MarkStyle style) {
        TextMarkStyle.Kind kind = switch (style.kind()) {
            case WAVY -> TextMarkStyle.Kind.WAVY;
            case UNDERLINE -> TextMarkStyle.Kind.UNDERLINE;
            case BACKGROUND -> TextMarkStyle.Kind.BACKGROUND;
        };
        return new TextMarkStyle(kind, PluginScript.css(style.color()));
    }

    /**
     * The marks a marker gave for {@code text}, as the editor shows them.
     *
     * @throws IllegalArgumentException if there are none, one is missing or one goes beyond the end of the text
     */
    static List<TextMark> checked(List<Mark> marks, String text) {
        if (marks == null) {
            throw new IllegalArgumentException("A marker gave no list of marks");
        }
        List<TextMark> shown = new ArrayList<>(marks.size());
        for (Mark mark : marks) {
            if (mark == null) {
                throw new IllegalArgumentException("A marker gave null as a mark");
            }
            if (mark.to() > text.length()) {
                throw new IllegalArgumentException("A mark goes to " + mark.to() + ", beyond the end of the text at "
                        + text.length());
            }
            shown.add(textMark(mark));
        }
        return shown;
    }

    /** A marker that was added, with its marks in each script. */
    private final class Running {

        private final Marker marker;
        /** Set on any thread when it is taken away or fails. */
        private volatile boolean active = true;
        private final Map<ScriptDocument, ForScript> scripts = new HashMap<>();

        Running(Marker marker) {
            this.marker = marker;
        }

        /** {@code document} was parsed: the marker runs on the plugin's thread with the newest parse. */
        void parsed(ScriptDocument document) {
            if (!active) {
                return;
            }
            ForScript script = scripts.computeIfAbsent(document, made -> new ForScript(made.editor().addMarks()));
            if (script.pending.getAndSet(document.parsedScript()) == null) {
                thread.execute(() -> run(script));
            }
        }

        private void run(ForScript script) {
            ParsedScript parsed = script.pending.getAndSet(null);
            if (parsed == null || !active) {
                return;
            }
            List<TextMark> marks;
            try {
                marks = checked(marker.marks(parsed.text(), parsed.parsed()), parsed.text());
            } catch (Throwable e) {
                active = false;
                Platform.runLater(this::stop);
                failed.accept(e);
                return;
            }
            Platform.runLater(() -> {
                if (active) {
                    try {
                        script.marks.show(parsed.version(), marks);
                    } catch (IllegalArgumentException tooOld) {
                        // the text has moved on too far; the next parse brings new marks
                    }
                }
            });
        }

        void forget(ScriptDocument document) {
            ForScript script = scripts.remove(document);
            if (script != null) {
                script.marks.close();
            }
        }

        /** Takes the marker and its marks away; on the JavaFX thread. */
        void stop() {
            active = false;
            markers.remove(this);
            scripts.values().forEach(script -> script.marks.close());
            scripts.clear();
        }
    }

    /** What a marker shows in one script, and the newest parse it has still to run with. */
    private static final class ForScript {

        private final TextMarks marks;
        private final AtomicReference<ParsedScript> pending = new AtomicReference<>();

        ForScript(TextMarks marks) {
            this.marks = marks;
        }
    }
}
