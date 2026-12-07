package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import javafx.scene.Node;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.util.Collection;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.IntConsumer;
import java.util.function.Supplier;

/**
 * Text editor for one Fountain script, with line numbers.
 * <p>
 * A component: it contains a RichTextFX {@link CodeArea} and shows it via {@link #node()}. It reports changes of the
 * text and of the cursor line; what is highlighted is decided outside ({@link ScriptView}).
 */
final class ScriptEditor {

    private static final String STYLE_CLASS = "script-editor";
    /** Paragraph style of the line with the cursor (spec, 4.10: "aktuelle Zeile"). */
    private static final String CURRENT_LINE = "current-line";

    private final CodeArea codeArea = new CodeArea();
    private final Node node = new VirtualizedScrollPane<>(codeArea);

    ScriptEditor() {
        codeArea.getStyleClass().add(STYLE_CLASS);
        codeArea.setParagraphGraphicFactory(LineNumberFactory.get(codeArea));
        codeArea.setWrapText(true);
        // a paragraph style, not text: it changes neither the text nor what undo goes back to
        codeArea.currentParagraphProperty().addListener((observable, oldLine, newLine) -> markCurrentLine());
        codeArea.textProperty().addListener((observable, oldText, newText) -> markCurrentLine());
    }

    /**
     * Only the line of the cursor has the current-line style. Checks every line: a line split by Enter keeps the
     * style of the line it comes from, and replacing the text keeps none.
     */
    private void markCurrentLine() {
        int current = codeArea.getCurrentParagraph();
        for (int line = 0; line < codeArea.getParagraphs().size(); line++) {
            boolean marked = codeArea.getParagraph(line).getParagraphStyle().contains(CURRENT_LINE);
            if (marked != (line == current)) {
                codeArea.setParagraphStyle(line, line == current ? List.of(CURRENT_LINE) : List.of());
            }
        }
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

    /** Replaces the whole text as one change that can be undone. */
    void replaceText(String text) {
        codeArea.replaceText(text);
        codeArea.moveTo(0);
        codeArea.requestFollowCaret();
    }

    String getText() {
        return codeArea.getText();
    }

    /** The line of the cursor, counted from 0 like {@code Line.getLineNr()}. */
    int cursorLine() {
        return codeArea.getCurrentParagraph();
    }

    void requestFocus() {
        codeArea.requestFocus();
    }

    /**
     * Suggests and completes character names while typing ({@link NameCompletion}).
     *
     * @param script the parsed current text
     */
    void completeCharacterNames(Supplier<ParserResult> script) {
        new NameCompletion(codeArea, script);
    }

    /** {@code listener} gets the new text after every change. */
    void onTextChanged(Consumer<String> listener) {
        codeArea.textProperty().addListener((observable, oldText, newText) -> listener.accept(newText));
    }

    /** {@code listener} gets the new {@link #cursorLine()} whenever the cursor moves to another line. */
    void onCursorLineChanged(IntConsumer listener) {
        codeArea.currentParagraphProperty().addListener((observable, oldLine, newLine) -> listener.accept(newLine));
    }

    /** Shows the highlighting for the current text; the spans must cover exactly the whole text. */
    void showHighlighting(List<StyledSpan> spans) {
        codeArea.setStyleSpans(0, toStyleSpans(spans));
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
