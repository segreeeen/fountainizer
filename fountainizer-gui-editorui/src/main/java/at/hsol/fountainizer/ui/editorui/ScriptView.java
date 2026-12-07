package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.util.Duration;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicReference;

/**
 * Editor and preview of one script, side by side. Becomes the content of a tab.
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
final class ScriptView {

    enum PreviewMode { HTML, PDF }

    private static final double EDITOR_SHARE = 0.5;
    private static final Duration HTML_PREVIEW_DELAY = Duration.millis(250);
    private static final Duration PDF_PREVIEW_DELAY = Duration.millis(500);

    private final ScriptEditor editor = new ScriptEditor();
    private final HtmlPreview htmlPreview = new HtmlPreview();
    private final PdfPreview pdfPreview = new PdfPreview();
    private final ScriptProcessor processor = new ScriptProcessor();

    private final ToggleButton htmlButton = new ToggleButton(Messages.get("preview.html"));
    private final ToggleButton pdfButton = new ToggleButton(Messages.get("preview.pdf"));
    private final BorderPane previewArea = new BorderPane();
    private final ScriptToolbar toolbar = new ScriptToolbar(editor::run);
    private final SplitPane node = new SplitPane(new BorderPane(editor.node(), toolbar.node(), null, null, null),
            previewArea);

    private final PauseTransition htmlPreviewDelay = new PauseTransition(HTML_PREVIEW_DELAY);
    private final PauseTransition pdfPreviewDelay = new PauseTransition(PDF_PREVIEW_DELAY);

    private PreviewMode previewMode = PreviewMode.HTML;
    /** One thread parses for all scripts, the newest text of each. */
    private static final ExecutorService PARSING = Executors.newSingleThreadExecutor(runnable -> {
        Thread thread = new Thread(runnable, "parser");
        thread.setDaemon(true);
        return thread;
    });
    private static final System.Logger LOG = System.getLogger(ScriptView.class.getName());

    /** The newest parsed version of the text, for the preview after the typing pause. */
    private ScriptProcessor.ProcessedScript latest;
    /** The text to parse next; null while there is none. Only the newest counts. */
    private final AtomicReference<String> waiting = new AtomicReference<>();
    private final List<Runnable> parsedListeners = new ArrayList<>();
    private boolean closed;
    /** Held here: the setting knows it only weakly, so a closed view can go. Another page layout: a new preview. */
    private final ChangeListener<PageSetup> pageSwitch = (observable, oldSetup, setup) -> {
        if (!closed) {
            showPreview(previewMode);
        }
    };

    ScriptView() {
        node.setDividerPositions(EDITOR_SHARE);
        previewArea.setTop(previewSwitch());
        previewArea.setCenter(htmlPreview.node());

        editor.onTextChanged(this::show);
        editor.completeCharacterNames(() -> latest.parsed());
        editor.onCursorLineChanged(htmlPreview::followLine);
        editor.onSelectionChanged(() -> toolbar.showEmphasis(editor.emphasisAtSelection()));
        htmlPreviewDelay.setOnFinished(event -> updateHtmlPreview());
        pdfPreviewDelay.setOnFinished(event -> updatePdfPreview());
        Theme.pageSetupProperty().addListener(new WeakChangeListener<>(pageSwitch));
        latest = processor.process(editor.getText()); // the empty text: there is always a parse
        show(editor.getText());
    }

    Node node() {
        return node;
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

    /** Replaces a part of the text as one change that can be undone ({@link ScriptEditor#replace}). */
    void replace(TitlePage.TextEdit edit, boolean caretToEnd) {
        editor.replace(edit.start(), edit.end(), edit.replacement(), caretToEnd);
    }

    /** The current text, parsed. */
    ParserResult parsed() {
        return latest.parsed();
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

    void showPreview(PreviewMode mode) {
        previewMode = mode;
        (mode == PreviewMode.HTML ? htmlButton : pdfButton).setSelected(true);
        previewArea.setCenter(mode == PreviewMode.HTML ? htmlPreview.node() : pdfPreview.node());
        htmlPreviewDelay.stop();
        pdfPreviewDelay.stop();
        if (mode == PreviewMode.HTML) {
            updateHtmlPreview();
        } else {
            updatePdfPreview();
        }
    }

    private ToolBar previewSwitch() {
        ToggleGroup group = new ToggleGroup();
        htmlButton.setToggleGroup(group);
        pdfButton.setToggleGroup(group);
        htmlButton.setSelected(true);
        htmlButton.setOnAction(event -> showPreview(PreviewMode.HTML));
        pdfButton.setOnAction(event -> showPreview(PreviewMode.PDF));
        // a toggle group allows "nothing selected"; the preview always shows one of the two
        group.selectedToggleProperty().addListener((observable, oldToggle, newToggle) -> {
            if (newToggle == null) {
                oldToggle.setSelected(true);
            }
        });
        return new ToolBar(htmlButton, pdfButton);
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
            ScriptProcessor.ProcessedScript processed = processor.process(text);
            List<String> layout = ScriptLayout.lineClasses(processed.parsed().content(), lineCount(text));
            Platform.runLater(() -> parsed(text, processed, layout));
        } catch (RuntimeException e) {
            LOG.log(System.Logger.Level.WARNING, "The script could not be parsed", e);
        }
    }

    /** Shows a parse, unless the text has changed meanwhile: then a newer one is on its way. */
    private void parsed(String text, ScriptProcessor.ProcessedScript processed, List<String> layout) {
        if (closed || !text.equals(editor.getText())) {
            return;
        }
        latest = processed;
        editor.showHighlighting(processed.highlighting());
        editor.showLayout(layout);
        parsedListeners.forEach(Runnable::run);
    }

    private static int lineCount(String text) {
        return (int) text.chars().filter(character -> character == '\n').count() + 1;
    }

    private void updateHtmlPreview() {
        htmlPreview.show(latest.previewHtml());
        htmlPreview.followLine(editor.cursorLine());
    }

    private void updatePdfPreview() {
        pdfPreview.show(editor.getText());
    }
}
