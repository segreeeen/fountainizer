package at.hsol.fountainizer.ui.editorui;

import javafx.animation.PauseTransition;
import javafx.scene.Node;
import javafx.scene.control.SplitPane;
import javafx.util.Duration;

/**
 * Editor and preview of one script, side by side. After every change the text is parsed once and the editor shows
 * the new highlighting. The preview follows after a short typing pause: loading the page of a long script takes a
 * moment (about 260 ms for 155 pages) and would make typing stutter. The preview follows the cursor line.
 */
final class ScriptView {

    private static final double EDITOR_SHARE = 0.5;
    private static final Duration PREVIEW_DELAY = Duration.millis(250);

    private final ScriptEditor editor = new ScriptEditor();
    private final HtmlPreview preview = new HtmlPreview();
    private final ScriptProcessor processor = new ScriptProcessor();
    private final SplitPane node = new SplitPane(editor.node(), preview.node());
    private final PauseTransition previewDelay = new PauseTransition(PREVIEW_DELAY);

    /** The newest version of the text, for the preview after the typing pause. */
    private ScriptProcessor.ProcessedScript latest;

    ScriptView() {
        node.setDividerPositions(EDITOR_SHARE);
        editor.onTextChanged(this::show);
        editor.onCursorLineChanged(preview::followLine);
        previewDelay.setOnFinished(event -> preview.show(latest.previewHtml()));
        show(editor.getText());
    }

    Node node() {
        return node;
    }

    /** Replaces the whole text, e.g. after opening a file. */
    void setText(String text) {
        editor.setText(text);
    }

    void requestFocus() {
        editor.requestFocus();
    }

    private void show(String text) {
        latest = processor.process(text);
        editor.showHighlighting(latest.highlighting());
        previewDelay.playFromStart(); // every change restarts the pause
    }
}
