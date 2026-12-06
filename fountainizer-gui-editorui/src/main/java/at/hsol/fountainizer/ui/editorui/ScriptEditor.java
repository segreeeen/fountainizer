package at.hsol.fountainizer.ui.editorui;

import javafx.scene.Node;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.util.Collection;
import java.util.List;

/**
 * Text editor for one Fountain script, with line numbers and syntax highlighting after every change.
 * <p>
 * A component: it contains a RichTextFX {@link CodeArea} and shows it via {@link #node()}.
 */
final class ScriptEditor {

    private static final String STYLE_CLASS = "script-editor";

    private final CodeArea codeArea = new CodeArea();
    private final ScriptHighlighter highlighter = new ScriptHighlighter();
    private final Node node = new VirtualizedScrollPane<>(codeArea);

    ScriptEditor() {
        codeArea.getStyleClass().add(STYLE_CLASS);
        codeArea.setParagraphGraphicFactory(LineNumberFactory.get(codeArea));
        codeArea.setWrapText(true);
        codeArea.textProperty().addListener((observable, oldText, newText) -> highlight(newText));
    }

    /** The editor to put into a window. */
    Node node() {
        return node;
    }

    /** Replaces the whole text, e.g. after opening a file. Undo cannot go back before this text. */
    void setText(String text) {
        codeArea.replaceText(text);
        codeArea.moveTo(0);
        codeArea.requestFollowCaret();
        codeArea.getUndoManager().forgetHistory();
    }

    String getText() {
        return codeArea.getText();
    }

    void requestFocus() {
        codeArea.requestFocus();
    }

    private void highlight(String text) {
        codeArea.setStyleSpans(0, toStyleSpans(highlighter.highlight(text)));
    }

    private static StyleSpans<Collection<String>> toStyleSpans(List<StyledSpan> spans) {
        StyleSpansBuilder<Collection<String>> builder = new StyleSpansBuilder<>();
        if (spans.isEmpty()) {
            builder.add(List.of(), 0); // the builder needs at least one span, also for an empty text
        }
        for (StyledSpan span : spans) {
            builder.add(span.styles(), span.length());
        }
        return builder.create();
    }
}
