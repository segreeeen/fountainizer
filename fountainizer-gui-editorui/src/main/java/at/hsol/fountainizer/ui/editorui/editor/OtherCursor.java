package at.hsol.fountainizer.ui.editorui.editor;

import javafx.geometry.Bounds;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import javafx.util.Duration;
import org.fxmisc.richtext.Caret;
import org.fxmisc.richtext.CaretNode;
import org.fxmisc.richtext.CodeArea;

import java.util.Optional;

/**
 * The cursor of another person (plugin spec, 7.6), such as someone writing in the same script at the same time: a
 * cursor in their color that does not blink, with a tag with their name above it. It moves with the text; what the
 * user types right at it goes behind it, as that person did not write it. Used on the JavaFX thread only.
 */
public final class OtherCursor {

    private final ScriptEditor editor;
    private final Pane layer;
    private final Label tag = new Label();
    private final TextPlace place;

    /**
     * @param color a color of CSS, such as {@code #3a7bd5} or a color of the palette like {@code -fe-accent}
     */
    OtherCursor(ScriptEditor editor, CodeArea area, Pane layer, TextAnchor anchor, String name, String color) {
        this.editor = editor;
        this.layer = layer;
        CaretNode caret = new CaretNode("other-cursor", area);
        caret.setShowCaret(Caret.CaretVisibility.ON);
        caret.setBlinkRate(Duration.ZERO);
        caret.setStyle("-fx-stroke: " + color + "; -fx-stroke-width: 2;");
        tag.setText(name);
        tag.getStyleClass().add("other-cursor-name");
        // the text of the tag is light or dark, whichever can be read on the color
        tag.setStyle("-fx-background-color: " + color + "; -fx-text-fill: ladder(" + color
                + ", white 49%, black 50%);");
        tag.setVisible(false);
        layer.getChildren().add(tag);
        this.place = new TextPlace(editor, area, layer, anchor, caret, this::show);
    }

    /** Puts it at {@code position} of the text of {@code version}. */
    public void move(long version, int position) {
        if (place.isClosed()) {
            return;
        }
        place.follow(editor.createAnchor(version, position, Gravity.LEFT));
    }

    /** Where it is now in the text; from any thread. */
    public int position() {
        return place.anchor().position();
    }

    /** Whether it was closed, also with the script; from any thread. */
    public boolean isClosed() {
        return place.isClosed();
    }

    /** Removes it from the text. */
    public void close() {
        if (place.isClosed()) {
            return;
        }
        place.close();
        layer.getChildren().remove(tag);
        editor.cursorClosed(this);
    }

    /** Puts the tag right above the cursor; below it on the first line in sight, so it is not cut off. */
    private void show(Optional<Bounds> cursor) {
        if (cursor.isEmpty()) {
            tag.setVisible(false);
            return;
        }
        Bounds at = cursor.get();
        double height = tag.prefHeight(-1);
        double y = at.getMinY() - height >= 0 ? at.getMinY() - height : at.getMaxY();
        tag.relocate(at.getMinX(), y);
        tag.setVisible(true);
    }
}
