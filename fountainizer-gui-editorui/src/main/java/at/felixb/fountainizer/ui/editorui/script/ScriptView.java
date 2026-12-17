package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.plugin.internal.Scope;
import at.felixb.fountainizer.ui.editorui.editor.EditorStatusBar;
import at.felixb.fountainizer.ui.editorui.editor.ScriptEditor;
import at.felixb.fountainizer.ui.editorui.editor.ScriptLayout;
import at.felixb.fountainizer.ui.editorui.editor.StatusItem;
import at.felixb.fountainizer.ui.editorui.editor.TakeNumbers;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.parser.dialect.CharacterNotes;
import at.felixb.fountainizer.ui.editorui.parser.dialect.FountainizerBlock;
import at.felixb.fountainizer.ui.editorui.preview.HtmlPreview;
import at.felixb.fountainizer.ui.editorui.preview.PdfPreview;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import at.felixb.fountainizer.ui.editorui.settings.PageSetup;
import at.felixb.fountainizer.ui.editorui.text.TitlePage;
import at.felixb.fountainizer.ui.editorui.theme.Theme;

import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.Node;
import javafx.scene.layout.BorderPane;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.TreeMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Function;

/**
 * Editor and preview of one script. The editor becomes the content of a tab, the preview is shown in the preview
 * pane of the window while the tab is in front.
 * <p>
 * After every change the text is parsed once, in the background, so typing never waits for the parser (bigfish,
 * 4600 lines, takes about 20 ms); the editor then shows the new highlighting and layout. While the parser works,
 * new changes wait, and only the newest text is parsed next. The preview follows after
 * a short typing pause, because loading it takes a moment for long scripts and would make typing stutter. Only the
 * preview that is shown is updated; switching shows the other one at once with the newest text.
 * <ul>
 *   <li>HTML: after 250 ms; follows the cursor line (155 pages take about 260 ms to load).</li>
 *   <li>PDF: after 500 ms, made in the background (155 pages take about 300 ms); does not follow the cursor.</li>
 * </ul>
 */
public final class ScriptView {

    public enum PreviewMode { HTML, PDF }

    private static final Duration HTML_PREVIEW_DELAY = Duration.millis(250);
    private static final Duration PDF_PREVIEW_DELAY = Duration.millis(500);

    private final ScriptEditor editor = new ScriptEditor();
    private final HtmlPreview htmlPreview = new HtmlPreview();
    private final PdfPreview pdfPreview = new PdfPreview();
    private final ScriptProcessor processor = new ScriptProcessor();

    private final BorderPane previewArea = new BorderPane();
    /** The editor with the small bar under it; the toolbar belongs to the window. */
    private final EditorStatusBar statusBar;
    private final BorderPane editorArea;
    private final MissingPluginsBar missingPlugins = new MissingPluginsBar();
    /** Whether each plugin the script names is there; every plugin counts as running until it is known. */
    private Function<String, PluginPresence> pluginPresence = id -> PluginPresence.RUNNING;

    private final PauseTransition htmlPreviewDelay = new PauseTransition(HTML_PREVIEW_DELAY);
    private final PauseTransition pdfPreviewDelay = new PauseTransition(PDF_PREVIEW_DELAY);

    private PreviewMode previewMode = PreviewMode.HTML;
    /** The name in the header of the pages of the preview where the script has no title; null for none. */
    private String scriptName;
    /** One thread parses for all scripts, the newest text of each. */
    private static final ExecutorService PARSING = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "parser");
        thread.setDaemon(true);
        return thread;
    });
    private static final System.Logger LOG = System.getLogger(ScriptView.class.getName());

    /** The newest parsed version of the text, for the preview after the typing pause. */
    private ScriptProcessor.ProcessedScript latest;
    /** The text {@link #latest} was made of, and its version in the editor. */
    private String latestText;
    private long latestVersion;
    /**
     * The HTML preview was due while the parse of the text in the editor was still on its way; it is shown when that
     * parse arrives.
     */
    private boolean htmlPreviewWaits;
    /** The text to parse next; null while there is none. Only the newest counts. */
    private final AtomicReference<String> waiting = new AtomicReference<>();
    private final List<Runnable> parsedListeners = new ArrayList<>();
    /** The characters' details, which the editor does not show but the parser reads at the end. */
    private volatile List<CharacterNotes> characterDetails = List.of();
    /** The entries of the block at the end that the editor does not show, such as the options; read when parsing. */
    private volatile Map<String, String> blockEntries = Map.of();
    private boolean closed;
    /** Held here: the setting knows it only weakly, so a closed view can go. Another page layout: a new preview. */
    private final ChangeListener<PageSetup> pageSwitch = (observable, oldSetup, setup) -> {
        if (!closed) {
            showPreview(previewMode);
        }
    };
    /** Parses the text again when a parser extension is added or taken away; closed with the view. */
    private Registration extensionsWatch = () -> {
    };

    /**
     * @param statusItems the elements of the bar under the editor
     * @param scope       where the values of plugins are shown for this script
     */
    ScriptView(Register<StatusItem> statusItems, Scope scope) {
        statusBar = new EditorStatusBar(statusItems, scope);
        editorArea = new BorderPane(editor.node(), missingPlugins.node(), null, statusBar.node(), null);
        previewArea.setCenter(htmlPreview.node());

        editor.onTextChanged(this::show);
        editor.completeCharacterNames(() -> latest.parsed(), () -> editor.version() == latestVersion);
        editor.suggestTitleKeys(() -> ParserExtensions.shared().titlePageKeys());
        editor.onCursorLineChanged(htmlPreview::followLine);
        // editor and preview scroll together; a click in the preview goes to its line
        editor.onScrolled(line -> {
            if (Theme.scrollTogetherProperty().get() && previewMode == PreviewMode.HTML) {
                htmlPreview.scrollToLine(line);
            }
        });
        htmlPreview.onScrolledByUser(line -> {
            if (Theme.scrollTogetherProperty().get()) {
                editor.scrollToLine(line);
            }
        });
        htmlPreview.onLineClicked(editor::goToQuietly);
        editor.onCaretMoved(() -> statusBar.showPosition(editor.cursorLine(), editor.cursorColumn()));
        statusBar.showPosition(0, 0);
        htmlPreviewDelay.setOnFinished(event -> updateHtmlPreview());
        pdfPreviewDelay.setOnFinished(event -> updatePdfPreview());
        Theme.pageSetupProperty().addListener(new WeakChangeListener<>(pageSwitch));
        latest = processor.process(editor.getText()); // the empty text: there is always a parse
        latestText = editor.getText();
        latestVersion = editor.version();
        show(editor.getText());
        useCustomLooks();
        extensionsWatch = ParserExtensions.shared().onChange(() -> Platform.runLater(this::extensionsChanged));
    }

    /** The parser extensions changed: the editor gets their types, and the text is parsed again with them. */
    private void extensionsChanged() {
        if (!closed) {
            useCustomLooks();
            show(editor.getText());
        }
    }

    private void useCustomLooks() {
        editor.useCustomLooks(ParserExtensions.shared().customTypes(), ParserExtensions.shared().customMarkups());
    }

    /** The editor with the small bar under it. */
    Node editorNode() {
        return editorArea;
    }

    /** The preview, HTML or PDF ({@link #showPreview}). */
    Node previewNode() {
        return previewArea;
    }

    /** Replaces the whole text, e.g. after opening a file. */
    void setText(String text) {
        editor.setText(text);
    }

    String text() {
        return editor.getText();
    }

    /** Replaces the whole text as one change that can be undone. */
    void replaceText(String text) {
        editor.replaceText(text);
    }

    /**
     * Replaces a part of the text as one change that can be undone; for a new script, the text it starts with, which
     * cannot be undone ({@link ScriptEditor#replace}).
     */
    void replace(TitlePage.TextEdit edit, boolean newScript) {
        editor.replace(edit.start(), edit.end(), edit.replacement(), newScript);
    }

    /** What the block at the end holds, to parse with the text from now on; parses again. */
    void useBlock(Map<String, String> entries, List<CharacterNotes> details) {
        blockEntries = Map.copyOf(entries);
        characterDetails = List.copyOf(details);
        show(editor.getText());
    }

    /** The editor of the text, for the search. */
    ScriptEditor editor() {
        return editor;
    }

    /**
     * {@code text} parsed with the extensions of the editor: the latest parse if it was made of this text, else
     * parsed now, without highlighting it; the latest parse stays as it is.
     */
    ParserResult parsedOf(String text) {
        return latestText.equals(text) ? latest.parsed() : Parsers.create().parse(text);
    }

    /** The current text, parsed. */
    ParserResult parsed() {
        return latest.parsed();
    }

    /** The latest parse with the text it was made of. */
    ParsedScript parsedScript() {
        return new ParsedScript(latestText, latestVersion, latest.parsed());
    }

    /** {@code listener} runs after every change of the text; {@link #parsed()} may still be the one before. */
    void onTextChanged(Runnable listener) {
        editor.onTextChanged(text -> listener.run());
    }

    /** {@code listener} runs when {@link #parsed()} has become the parse of the current text. */
    void onParsed(Runnable listener) {
        parsedListeners.add(listener);
    }

    /** Stops the background work; the view is not used any more. */
    void close() {
        closed = true;
        extensionsWatch.close();
        editor.close();
        htmlPreviewDelay.stop();
        pdfPreviewDelay.stop();
        pdfPreview.close();
    }

    /** Does an action of the toolbar, e.g. from its shortcut. */
    void run(EditorAction action) {
        editor.run(action);
    }

    void requestFocus() {
        editor.requestFocus();
    }

    /** Puts the cursor there and shows it (lines and columns from 0). */
    void goTo(int line, int column) {
        editor.goTo(line, column);
    }

    /** The line of the cursor, from 0. */
    int cursorLine() {
        return editor.cursorLine();
    }

    PreviewMode previewMode() {
        return previewMode;
    }

    void showPreview(PreviewMode mode) {
        previewMode = mode;
        previewArea.setCenter(mode == PreviewMode.HTML ? htmlPreview.node() : pdfPreview.node());
        htmlPreviewDelay.stop();
        pdfPreviewDelay.stop();
        if (mode == PreviewMode.HTML) {
            updateHtmlPreview();
        } else {
            updatePdfPreview();
        }
    }

    private void show(String text) {
        if (waiting.getAndSet(text) == null) {
            PARSING.execute(this::parseWaiting); // else a parse is planned already and will take this text
        }
        // every change restarts the pause of the preview that is shown
        (previewMode == PreviewMode.HTML ? htmlPreviewDelay : pdfPreviewDelay).playFromStart();
    }

    /** On the parser thread. */
    private void parseWaiting() {
        String text = waiting.getAndSet(null);
        if (text == null) {
            return;
        }
        try {
            ScriptProcessor.ProcessedScript processed = processor.process(text,
                    withBlock(text));
            int lines = lineCount(text);
            List<String> layout = ScriptLayout.lineClasses(processed.parsed().content(), lines);
            int[] takes = TakeNumbers.of(processed.parsed().content(), lines, processed.options().takeNumbers());
            Platform.runLater(() -> parsed(text, processed, layout, takes));
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The script could not be parsed", e);
        }
    }

    /** Shows a parse, unless the text has changed meanwhile: then a newer one is on its way. */
    private void parsed(String text, ScriptProcessor.ProcessedScript processed, List<String> layout, int[] takes) {
        if (closed || !text.equals(editor.getText())) {
            return;
        }
        latest = processed;
        latestText = text;
        latestVersion = editor.version(); // the text is the editor's, so this is its version
        editor.showHighlighting(processed.highlighting());
        editor.showLayout(layout);
        editor.showTakeNumbers(takes);
        checkPlugins();
        editor.scriptParsed();
        parsedListeners.forEach(Runnable::run);
        if (htmlPreviewWaits && previewMode == PreviewMode.HTML) {
            updateHtmlPreview();
        }
    }

    /** Tells from now on whether a plugin the script names is there; the bar above the editor says if one is not. */
    void usePluginPresence(Function<String, PluginPresence> presence) {
        pluginPresence = presence;
        checkPlugins();
    }

    /** Shows above the editor which plugins the script names in its options that are not running. */
    void checkPlugins() {
        Map<String, PluginPresence> missing = new TreeMap<>();
        for (String id : latest.options().plugins()) {
            PluginPresence presence = pluginPresence.apply(id);
            if (presence != PluginPresence.RUNNING) {
                missing.put(id, presence);
            }
        }
        missingPlugins.show(missing);
    }

    private static int lineCount(String text) {
        return (int) text.chars().filter(character -> character == '\n').count() + 1;
    }

    /**
     * Uses {@code name} from now on in the header of the pages of the preview where the script has no title: the
     * name of its file without the extension, null for none. The preview shown is made again if the name changed.
     */
    void useScriptName(String name) {
        if (Objects.equals(scriptName, name)) {
            return;
        }
        scriptName = name;
        if (previewMode == PreviewMode.HTML) {
            htmlPreviewDelay.playFromStart();
        } else {
            pdfPreviewDelay.playFromStart();
        }
    }

    /**
     * Shows the latest parse in the HTML preview, if it is of the text in the editor; else the preview waits for the
     * parse of that text, which {@link #parsed} then shows.
     */
    private void updateHtmlPreview() {
        if (!latestText.equals(editor.getText())) {
            htmlPreviewWaits = true;
            return;
        }
        htmlPreviewWaits = false;
        htmlPreview.show(latest.previewHtml(scriptName));
        htmlPreview.followLine(editor.cursorLine());
    }

    private void updatePdfPreview() {
        pdfPreview.show(withBlock(editor.getText()), scriptName);
    }

    /** {@code text} with the block at its end that the editor does not show: as the script is in its file. */
    private String withBlock(String text) {
        return FountainizerBlock.join(text, blockEntries, characterDetails);
    }
}
