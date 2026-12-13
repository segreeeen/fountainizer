package at.felixb.fountainizer.ui.editorui.editor;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.scene.layout.Pane;
import org.fxmisc.richtext.Caret;
import org.fxmisc.richtext.CaretNode;
import org.fxmisc.richtext.CodeArea;

import java.util.Objects;
import java.util.Optional;
import java.util.function.Consumer;

/**
 * A place in the text that something on the layer above the text is shown at, such as provisional text or the
 * cursor of another person. It follows an anchor, and tells where the place is on the layer whenever that changes:
 * when the text changes, and when the editor scrolls or zooms.
 * <p>
 * It works with a caret of RichTextFX at the place, which may be shown or not: RichTextFX knows where its carets are
 * on the screen. That caret moves with the text by its own rules; once the editor is done with a change, it is put
 * where the anchor is. Used on the JavaFX thread only.
 */
final class TextPlace {

    private final ScriptEditor editor;
    private final CodeArea area;
    private final Pane layer;
    private final CaretNode caret;
    private final Consumer<Optional<Bounds>> onLayer;
    private final ChangeListener<Optional<Bounds>> following = (observable, oldBounds, bounds) -> tell(bounds);
    /** Changed and closed on the JavaFX thread; read from any. */
    private volatile TextAnchor anchor;
    private volatile boolean closed;

    /**
     * @param caret   a caret of RichTextFX not yet added to the area; it is added here, and removed on closing
     * @param onLayer told where the place is on the layer, or nothing while it is out of sight
     */
    TextPlace(ScriptEditor editor, CodeArea area, Pane layer, TextAnchor anchor, CaretNode caret,
              Consumer<Optional<Bounds>> onLayer) {
        this.editor = editor;
        this.area = area;
        this.layer = layer;
        this.anchor = Objects.requireNonNull(anchor);
        this.caret = caret;
        this.onLayer = onLayer;
        area.addCaret(caret);
        caret.moveTo(Math.min(anchor.position(), area.getLength()));
        caret.caretBoundsProperty().addListener(following);
        editor.placeAdded(this);
    }

    /** A caret that is not shown, for a place only something on the layer marks. */
    static CaretNode hiddenCaret(CodeArea area, String name) {
        CaretNode caret = new CaretNode(name, area);
        caret.setShowCaret(Caret.CaretVisibility.OFF);
        return caret;
    }

    /** From now on it follows {@code moved}; the anchor it followed before is released. */
    void follow(TextAnchor moved) {
        if (closed) {
            moved.release();
            return;
        }
        anchor.release();
        anchor = moved;
        caret.moveTo(Math.min(moved.position(), area.getLength()));
    }

    TextAnchor anchor() {
        return anchor;
    }

    /** Tells where the place is on the layer now; for instance after what is shown there changed. */
    void tell() {
        tell(caret.getCaretBounds());
    }

    /** The text changed: once the editor is done with the change, the caret goes where the anchor is. */
    void textChanged() {
        Platform.runLater(() -> {
            if (!closed) {
                caret.moveTo(Math.min(anchor.position(), area.getLength()));
            }
        });
    }

    boolean isClosed() {
        return closed;
    }

    /** Releases the anchor and removes the caret; nothing more is told. */
    void close() {
        if (closed) {
            return;
        }
        closed = true;
        anchor.release();
        caret.caretBoundsProperty().removeListener(following);
        area.removeCaret(caret);
        caret.dispose(); // else it keeps following the text, with a position that may no longer be in it
        editor.placeRemoved(this);
    }

    private void tell(Optional<Bounds> onScreen) {
        if (closed) {
            return;
        }
        onLayer.accept(onScreen.map(layer::screenToLocal));
    }
}
