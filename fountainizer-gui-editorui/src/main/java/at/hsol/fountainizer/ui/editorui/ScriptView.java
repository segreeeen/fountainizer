package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.ToolBar;
import javafx.scene.layout.BorderPane;
import javafx.util.Duration;

/**
 * Editor and preview of one script, side by side. Becomes the content of a tab.
 * <p>
 * After every change the text is parsed once and the editor shows the new highlighting. The preview follows after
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
    private final SplitPane node = new SplitPane(editor.node(), previewArea);

    private final PauseTransition htmlPreviewDelay = new PauseTransition(HTML_PREVIEW_DELAY);
    private final PauseTransition pdfPreviewDelay = new PauseTransition(PDF_PREVIEW_DELAY);

    private PreviewMode previewMode = PreviewMode.HTML;
    /** The newest version of the text, for the preview after the typing pause. */
    private ScriptProcessor.ProcessedScript latest;

    ScriptView() {
        node.setDividerPositions(EDITOR_SHARE);
        previewArea.setTop(previewSwitch());
        previewArea.setCenter(htmlPreview.node());

        editor.onTextChanged(this::show);
        editor.completeCharacterNames(() -> latest.parsed());
        editor.onCursorLineChanged(htmlPreview::followLine);
        htmlPreviewDelay.setOnFinished(event -> updateHtmlPreview());
        pdfPreviewDelay.setOnFinished(event -> updatePdfPreview());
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

    /** The current text, parsed. */
    ParserResult parsed() {
        return latest.parsed();
    }

    /** {@code listener} runs after every change, when the new text has been parsed. */
    void onTextChanged(Runnable listener) {
        editor.onTextChanged(text -> listener.run()); // after show(), which was added first
    }

    /** Stops the background work; the view is not used any more. */
    void close() {
        htmlPreviewDelay.stop();
        pdfPreviewDelay.stop();
        pdfPreview.close();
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
        latest = processor.process(text);
        editor.showHighlighting(latest.highlighting());
        editor.showLayout(ScriptLayout.lineClasses(latest.parsed().content(), lineCount(text)));
        // every change restarts the pause of the preview that is shown
        (previewMode == PreviewMode.HTML ? htmlPreviewDelay : pdfPreviewDelay).playFromStart();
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
