package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.Node;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.List;
import java.util.Objects;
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
    /** Must match the font of {@code .script-editor .text} in editor.css. */
    private static final Font FONT = Font.font("Courier Prime", 15);
    private static final String MEASURED = "0123456789";

    private final CodeArea codeArea = new CodeArea();
    private final Node node = new VirtualizedScrollPane<>(codeArea);
    /** The layout class of every line ({@link ScriptLayout}), from the latest parse. */
    private List<String> lineClasses = List.of();
    private String layoutStylesheet;
    /** Held here: the setting knows it only weakly, so a closed editor can go. */
    private final ChangeListener<Boolean> layoutSwitch = (observable, wasOn, on) -> {
        updateLayoutStylesheet();
        updateParagraphStyles();
    };

    ScriptEditor() {
        codeArea.getStyleClass().add(STYLE_CLASS);
        codeArea.setParagraphGraphicFactory(LineNumberFactory.get(codeArea));
        codeArea.setWrapText(true);
        // paragraph styles, not text: they change neither the text nor what undo goes back to
        codeArea.currentParagraphProperty().addListener((observable, oldLine, newLine) -> updateParagraphStyles());
        codeArea.textProperty().addListener((observable, oldText, newText) -> updateParagraphStyles());
        codeArea.widthProperty().addListener((observable, oldWidth, newWidth) -> updateLayoutStylesheet());
        Theme.screenplayLayoutProperty().addListener(new WeakChangeListener<>(layoutSwitch));
    }

    /**
     * Gives every line its paragraph styles: its layout class, and the current-line style for the line of the
     * cursor. Checks every line: a line split by Enter keeps the styles of the line it comes from, and replacing
     * the text keeps none.
     */
    private void updateParagraphStyles() {
        int current = codeArea.getCurrentParagraph();
        boolean layout = Theme.screenplayLayoutProperty().get();
        for (int line = 0; line < codeArea.getParagraphs().size(); line++) {
            List<String> styles = new ArrayList<>(2);
            String layoutClass = layout && line < lineClasses.size() ? lineClasses.get(line) : null;
            if (layoutClass != null) {
                styles.add(layoutClass);
            }
            if (line == current) {
                styles.add(CURRENT_LINE);
            }
            if (!codeArea.getParagraph(line).getParagraphStyle().equals(styles)) {
                codeArea.setParagraphStyle(line, styles);
            }
        }
    }

    /**
     * Shows the screenplay layout for the current text (spec, 4.11), if it is switched on.
     *
     * @param classes the layout class of every line, null for lines without one
     */
    void showLayout(List<String> classes) {
        lineClasses = classes;
        updateLayoutStylesheet(); // the line numbers may have grown by a digit
        updateParagraphStyles();
    }

    /** The paddings of the layout depend on the width of the editor: a stylesheet of its own. */
    private void updateLayoutStylesheet() {
        String stylesheet = null;
        if (Theme.screenplayLayoutProperty().get() && codeArea.getWidth() > 0) {
            Node lineNumber = codeArea.lookup(".lineno");
            double numbers = lineNumber == null ? 0 : lineNumber.getLayoutBounds().getWidth();
            String css = ScriptLayout.css(characterWidth(), codeArea.getWidth() - numbers);
            stylesheet = "data:text/css;base64,"
                    + Base64.getEncoder().encodeToString(css.getBytes(StandardCharsets.UTF_8));
        }
        if (Objects.equals(stylesheet, layoutStylesheet)) {
            return;
        }
        if (layoutStylesheet != null) {
            codeArea.getStylesheets().remove(layoutStylesheet);
        }
        if (stylesheet != null) {
            codeArea.getStylesheets().add(stylesheet);
        }
        layoutStylesheet = stylesheet;
    }

    private static double characterWidth() {
        Text text = new Text(MEASURED);
        text.setFont(FONT);
        return text.getLayoutBounds().getWidth() / MEASURED.length();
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
