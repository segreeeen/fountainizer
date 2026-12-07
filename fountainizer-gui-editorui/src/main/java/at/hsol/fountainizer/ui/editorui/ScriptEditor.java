package at.hsol.fountainizer.ui.editorui;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import javafx.animation.PauseTransition;
import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.beans.value.WeakChangeListener;
import javafx.scene.Node;
import javafx.scene.text.Font;
import javafx.scene.text.Text;
import javafx.util.Duration;
import org.fxmisc.flowless.VirtualizedScrollPane;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.LineNumberFactory;
import org.fxmisc.richtext.model.TwoDimensional.Bias;
import org.fxmisc.richtext.model.StyleSpan;
import org.fxmisc.richtext.model.StyleSpans;
import org.fxmisc.richtext.model.StyleSpansBuilder;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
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
    private static final Duration MEASURE_DELAY = Duration.millis(100);
    /** Lines above and below the screen that get their paragraph styles too, so scrolling a little shows them. */
    private static final int STYLED_AROUND = 100;

    private final CodeArea codeArea = new CodeArea();
    private final Node node = new VirtualizedScrollPane<>(codeArea);
    /** The layout class of every line ({@link ScriptLayout}), from the latest parse. */
    private List<String> lineClasses = List.of();
    /** The line that has the current-line style. */
    private int markedLine = -1;
    /** Whether styling the lines brought on screen by scrolling is already planned. */
    private boolean stylingScrolled;
    /** Width of the line numbers when the layout stylesheet was made; they grow with the number of lines. */
    private int lineNumberDigits = -1;
    /** The line numbers can be measured only after the next layout of the editor. */
    private final PauseTransition measureLater = new PauseTransition(MEASURE_DELAY);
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
        codeArea.currentParagraphProperty().addListener((observable, oldLine, newLine) -> markCurrentLine());
        // the layout classes move with their lines; they are set anew only after the next parse (showLayout)
        codeArea.textProperty().addListener((observable, oldText, newText) -> markCurrentLine());
        codeArea.widthProperty().addListener((observable, oldWidth, newWidth) -> updateLayoutStylesheet());
        measureLater.setOnFinished(event -> updateLayoutStylesheet());
        codeArea.estimatedScrollYProperty().addListener((observable, oldY, newY) -> scrolled());
        codeArea.heightProperty().addListener((observable, oldHeight, newHeight) -> scrolled());
        Theme.screenplayLayoutProperty().addListener(new WeakChangeListener<>(layoutSwitch));
    }

    /**
     * Gives the lines on screen, and some around them, their paragraph styles from the latest parse: the layout
     * class, and the current-line style for the line of the cursor. Every change of a paragraph style costs (about
     * a quarter of a millisecond), so a long script gets them only where they are seen; scrolling brings the
     * others ({@link #scrolled()}). Only lines whose styles differ are changed.
     */
    private void updateParagraphStyles() {
        int current = codeArea.getCurrentParagraph();
        boolean layout = Theme.screenplayLayoutProperty().get();
        int lines = codeArea.getParagraphs().size();
        int first;
        int last;
        try {
            first = codeArea.firstVisibleParToAllParIndex();
            last = codeArea.lastVisibleParToAllParIndex();
        } catch (RuntimeException e) { // nothing laid out yet: the start of the text
            first = 0;
            last = 0;
        }
        int from = Math.max(0, first - STYLED_AROUND);
        int to = Math.min(lines, last + 1 + STYLED_AROUND);
        for (int line = from; line < to; line++) {
            String layoutClass = layout && line < lineClasses.size() ? lineClasses.get(line) : null;
            setStyles(line, layoutClass, line == current);
        }
        if (current < from || current >= to) {
            markCurrentLine();
        }
        markedLine = current;
    }

    /** After scrolling: the lines now on screen get their styles, once the editor has been laid out. */
    private void scrolled() {
        if (!stylingScrolled) {
            stylingScrolled = true;
            Platform.runLater(() -> {
                stylingScrolled = false;
                updateParagraphStyles();
            });
        }
    }

    /**
     * Moves the current-line style to the line of the cursor; the layout classes stay. A line split by Enter keeps
     * the styles of the line it comes from, so the line marked before may not be the only one.
     */
    private void markCurrentLine() {
        int current = codeArea.getCurrentParagraph();
        int lines = codeArea.getParagraphs().size();
        for (int line : new int[]{markedLine, markedLine + 1, current}) {
            if (line >= 0 && line < lines) {
                setStyles(line, layoutClassOf(line), line == current);
            }
        }
        markedLine = current;
    }

    private String layoutClassOf(int line) {
        for (String style : codeArea.getParagraph(line).getParagraphStyle()) {
            if (!style.equals(CURRENT_LINE)) {
                return style;
            }
        }
        return null;
    }

    private void setStyles(int line, String layoutClass, boolean current) {
        List<String> styles = layoutClass == null
                ? (current ? List.of(CURRENT_LINE) : List.of())
                : (current ? List.of(layoutClass, CURRENT_LINE) : List.of(layoutClass));
        if (!codeArea.getParagraph(line).getParagraphStyle().equals(styles)) {
            codeArea.setParagraphStyle(line, styles);
        }
    }

    /**
     * Shows the screenplay layout for the current text (spec, 4.11), if it is switched on.
     *
     * @param classes the layout class of every line, null for lines without one
     */
    void showLayout(List<String> classes) {
        lineClasses = classes;
        int digits = String.valueOf(classes.size()).length();
        if (digits != lineNumberDigits) {
            lineNumberDigits = digits;
            measureLater.playFromStart(); // once the line numbers are laid out with the new width
        }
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

    /** Does an action of the toolbar on the text: one step for undo. */
    void run(EditorAction action) {
        String text = codeArea.getText();
        int start = codeArea.getSelection().getStart();
        int end = codeArea.getSelection().getEnd();
        ScriptEdits.Edit edit = switch (action) {
            case BOLD -> ScriptEdits.toggleEmphasis(text, start, end, EmphasisScanner.Kind.BOLD);
            case ITALIC -> ScriptEdits.toggleEmphasis(text, start, end, EmphasisScanner.Kind.ITALIC);
            case UNDERLINE -> ScriptEdits.toggleEmphasis(text, start, end, EmphasisScanner.Kind.UNDERLINE);
            case NOTE -> ScriptEdits.toggleAround(text, start, end, "[[", "]]");
            case BONEYARD -> ScriptEdits.toggleAround(text, start, end, "/*", "*/");
            case HEADING -> ScriptEdits.toggleLineMark(text, start, end, ScriptEdits.LineMark.HEADING);
            case CHARACTER -> ScriptEdits.toggleLineMark(text, start, end, ScriptEdits.LineMark.CHARACTER);
            case TRANSITION -> ScriptEdits.toggleLineMark(text, start, end, ScriptEdits.LineMark.TRANSITION);
            case CENTERED -> ScriptEdits.toggleLineMark(text, start, end, ScriptEdits.LineMark.CENTERED);
            case LYRICS -> ScriptEdits.toggleLineMark(text, start, end, ScriptEdits.LineMark.LYRICS);
            case PAGE_BREAK -> ScriptEdits.togglePageBreak(text, codeArea.getCaretPosition());
        };
        if (edit != null) {
            // its own step: not merged with what was typed before or after
            codeArea.getUndoManager().preventMerge();
            codeArea.replaceText(edit.from(), edit.to(), edit.replacement());
            codeArea.getUndoManager().preventMerge();
            codeArea.selectRange(edit.selectionStart(), edit.selectionEnd());
            codeArea.requestFollowCaret();
        }
        codeArea.requestFocus();
    }

    /**
     * The emphasis at the cursor or of the selection, for the toolbar; none for a selection over several lines.
     */
    Set<EmphasisScanner.Kind> emphasisAtSelection() {
        int start = codeArea.getSelection().getStart();
        int end = codeArea.getSelection().getEnd();
        int line = codeArea.offsetToPosition(start, Bias.Forward).getMajor();
        int lineEnd = codeArea.offsetToPosition(end, Bias.Backward).getMajor();
        if (line != lineEnd) {
            return EnumSet.noneOf(EmphasisScanner.Kind.class);
        }
        int lineStart = codeArea.getAbsolutePosition(line, 0);
        return EmphasisToggle.kindsAt(codeArea.getParagraph(line).getText(), start - lineStart, end - lineStart);
    }

    /** {@code listener} runs whenever the cursor or the selection moves, or the text changes. */
    void onSelectionChanged(Runnable listener) {
        codeArea.selectionProperty().addListener((observable, oldSelection, selection) -> listener.run());
        codeArea.caretPositionProperty().addListener((observable, oldPosition, position) -> listener.run());
        codeArea.textProperty().addListener((observable, oldText, text) -> listener.run());
    }

    /** {@code listener} gets the new text after every change. */
    void onTextChanged(Consumer<String> listener) {
        codeArea.textProperty().addListener((observable, oldText, newText) -> listener.accept(newText));
    }

    /** {@code listener} gets the new {@link #cursorLine()} whenever the cursor moves to another line. */
    void onCursorLineChanged(IntConsumer listener) {
        codeArea.currentParagraphProperty().addListener((observable, oldLine, newLine) -> listener.accept(newLine));
    }

    /**
     * Shows the highlighting for the current text; the spans must cover exactly the whole text. Only lines whose
     * styles change are set: a keystroke usually changes one line, and setting all of a long script costs.
     */
    void showHighlighting(List<StyledSpan> spans) {
        List<List<StyledSpan>> lines = byLine(spans);
        if (lines == null) {
            codeArea.setStyleSpans(0, toStyleSpans(spans));
            return;
        }
        for (int line = 0; line < lines.size(); line++) {
            List<StyledSpan> wanted = lines.get(line);
            if (!sameStyles(codeArea.getParagraph(line).getStyleSpans(), wanted)) {
                codeArea.setStyleSpans(line, 0, toStyleSpans(wanted));
            }
        }
    }

    /**
     * The spans split into the lines of the editor, without the line breaks; null if they do not fit the lines
     * (the highlighting never has spans across a line break, so then the text is not the one they were made for).
     */
    private List<List<StyledSpan>> byLine(List<StyledSpan> spans) {
        int lineCount = codeArea.getParagraphs().size();
        List<List<StyledSpan>> lines = new ArrayList<>(lineCount);
        int span = 0;
        for (int line = 0; line < lineCount; line++) {
            List<StyledSpan> spansOfLine = new ArrayList<>();
            int left = codeArea.getParagraph(line).length();
            while (left > 0) {
                if (span >= spans.size() || spans.get(span).length() > left) {
                    return null;
                }
                StyledSpan piece = spans.get(span++);
                spansOfLine.add(piece);
                left -= piece.length();
            }
            while (span < spans.size() && spans.get(span).length() == 0) {
                span++;
            }
            if (line < lineCount - 1) {
                if (span >= spans.size() || spans.get(span).length() != 1) {
                    return null;
                }
                span++; // the line break
            }
            lines.add(spansOfLine);
        }
        return span == spans.size() ? lines : null;
    }

    /** Whether a line shows these styles already: equal styles side by side count as one span. */
    private static boolean sameStyles(StyleSpans<Collection<String>> shown, List<StyledSpan> wanted) {
        return merged(shownSpans(shown)).equals(merged(wanted));
    }

    private static List<StyledSpan> shownSpans(StyleSpans<Collection<String>> shown) {
        List<StyledSpan> spans = new ArrayList<>(shown.getSpanCount());
        for (StyleSpan<Collection<String>> span : shown) {
            spans.add(new StyledSpan(span.getLength(), List.copyOf(span.getStyle())));
        }
        return spans;
    }

    private static List<StyledSpan> merged(List<StyledSpan> spans) {
        List<StyledSpan> merged = new ArrayList<>(spans.size());
        for (StyledSpan span : spans) {
            if (span.length() == 0) {
                continue;
            }
            StyledSpan last = merged.isEmpty() ? null : merged.getLast();
            if (last != null && last.styles().equals(span.styles())) {
                merged.set(merged.size() - 1, new StyledSpan(last.length() + span.length(), last.styles()));
            } else {
                merged.add(span);
            }
        }
        return merged;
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
