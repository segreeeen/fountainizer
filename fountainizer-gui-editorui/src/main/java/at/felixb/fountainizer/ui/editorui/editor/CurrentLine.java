package at.felixb.fountainizer.ui.editorui.editor;

import javafx.beans.property.ObjectProperty;
import javafx.beans.property.SimpleObjectProperty;
import javafx.collections.ListChangeListener;
import javafx.collections.ObservableList;
import javafx.scene.Parent;
import javafx.scene.layout.Region;
import javafx.scene.paint.Color;
import javafx.scene.paint.Paint;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.PathElement;
import org.fxmisc.richtext.CodeArea;
import org.fxmisc.richtext.Selection;
import org.fxmisc.richtext.SelectionImpl;
import org.fxmisc.richtext.SelectionPath;

import java.util.Collection;

/**
 * The background of the line of the cursor: the line on screen the cursor is in, from where its text starts to the
 * right edge of the text area. It is drawn like a selection, behind the text, and is hidden while text is selected.
 * <p>
 * A paragraph style would do the same, but it would rebuild the line on every click into another line, and a drag
 * started there would get lost. RichTextFX's own line highlighter is drawn like this too, but on an empty line its
 * background reaches down to the bottom of the line's padding. The last line has the empty space below the text as
 * its padding, so it would fill the whole window below the text. This background ends where the text of the line
 * ends.
 */
final class CurrentLine {

    /** A rectangle of a path has five elements: a move and four lines. Only the first is the cursor's line. */
    private static final int RECTANGLE = 5;

    private final CodeArea area;
    private final ObjectProperty<Paint> fill = new SimpleObjectProperty<>(Color.TRANSPARENT);
    private final Selection<Collection<String>, String, Collection<String>> line;

    CurrentLine(CodeArea area) {
        this.area = area;
        this.line = new SelectionImpl<>("current-line", area, this::configure);
        area.addSelection(line);
        area.caretBoundsProperty().addListener((observable, oldBounds, bounds) -> {
            if (bounds.isPresent()) { // the cursor's line is laid out, so its lines on screen are known
                update();
            }
        });
        area.selectionProperty().addListener((observable, oldSelection, selection) -> update());
    }

    /** The color of the background. */
    void setFill(Paint paint) {
        fill.set(paint);
    }

    /** Covers the line on screen the cursor is in, or nothing while text is selected. */
    private void update() {
        int caret = area.getCaretPosition();
        if (area.getSelection().getLength() > 0) {
            line.selectRange(caret, caret);
            return;
        }
        int paragraph = area.getCurrentParagraph();
        int start;
        int end;
        try {
            start = area.getCurrentLineStartInParargraph();
            end = Math.max(start, area.getCurrentLineEndInParargraph());
        } catch (RuntimeException e) { // the cursor's paragraph is not laid out
            return;
        }
        int from = area.getAbsolutePosition(paragraph, start);
        // an empty selection is not drawn: on an empty line it takes the line break, or reaches past the end
        int to = Math.max(area.getAbsolutePosition(paragraph, end), from + 1);
        if (line.getStartPosition() != from || line.getEndPosition() != to) {
            line.selectRange(from, to);
        }
    }

    /** Each paragraph draws the selection with a path of its own; it is fitted whenever the paragraph redraws it. */
    private void configure(SelectionPath path) {
        path.highlightFillProperty().bind(fill);
        path.getElements().addListener((ListChangeListener<PathElement>) change -> {
            while (change.next()) {
                if (change.wasAdded() || change.wasReplaced()) {
                    fit(path);
                }
            }
        });
    }

    /**
     * Keeps the first rectangle of the path, the cursor's line, stretched to the right edge of the paragraph and
     * ending above the paragraph's padding at the bottom, and puts it behind the text.
     */
    private static void fit(SelectionPath path) {
        Parent parent = path.getParent();
        if (!(parent instanceof Region paragraph)) {
            return;
        }
        ObservableList<PathElement> elements = path.getElements();
        if (elements.size() > RECTANGLE) {
            elements.remove(RECTANGLE, elements.size());
        }
        double right = paragraph.getLayoutBounds().getWidth();
        double bottom = paragraph.getHeight() - paragraph.getInsets().getBottom();
        for (int i = 0; i < elements.size(); i++) {
            PathElement element = elements.get(i);
            if (element instanceof LineTo to) {
                if (i == 1 || i == 2) { // the right side of the rectangle
                    to.setX(right);
                }
                to.setY(Math.min(to.getY(), bottom));
            } else if (element instanceof MoveTo move) {
                move.setY(Math.min(move.getY(), bottom));
            }
        }
        path.toBack();
    }
}
