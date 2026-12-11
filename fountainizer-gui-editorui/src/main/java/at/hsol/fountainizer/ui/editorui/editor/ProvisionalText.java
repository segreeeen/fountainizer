package at.hsol.fountainizer.ui.editorui.editor;

import javafx.application.Platform;
import javafx.beans.value.ChangeListener;
import javafx.geometry.Bounds;
import javafx.scene.control.IndexRange;
import javafx.scene.control.Label;
import javafx.scene.layout.Pane;
import org.fxmisc.richtext.Caret;
import org.fxmisc.richtext.CaretNode;
import org.fxmisc.richtext.CodeArea;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

/**
 * Text that is not yet part of the script, such as what speech recognition guesses before a sentence is done
 * (plugin spec, 8.4). It is shown at its place, underlined and dimmed, on a layer above the text: it is not parsed,
 * saved, backed up, found or undone, and no change of the text is told for it. When it is taken over
 * ({@link #commit}), it replaces the selection it was started on, as one step for undo.
 * <p>
 * Its place moves with the text, as an anchor does: typing before it pushes it along. Shown above the text, it
 * covers the rest of its line instead of pushing it aside. It is cancelled when the user selects other text or clicks
 * into it, when the script is closed, and when another one is started. Used on the JavaFX thread only.
 */
public final class ProvisionalText {

    private final ScriptEditor editor;
    private final CodeArea area;
    private final Pane layer;
    /** Where the selection it replaces starts and ends; both at the cursor without a selection. */
    private final TextAnchor from;
    private final TextAnchor to;
    /** An invisible caret at its place, which gives where that is on the screen, also while scrolling. */
    private final CaretNode place;
    private final Label label = new Label();
    private final ChangeListener<Optional<Bounds>> following = (observable, oldBounds, bounds) -> follow(bounds);
    private final List<Runnable> cancelListeners = new ArrayList<>();
    private boolean active = true;
    /** Whether the user changed the text since it started: then the cursor stays where the user writes. */
    private boolean userWrote;

    ProvisionalText(ScriptEditor editor, CodeArea area, Pane layer, int start, int end) {
        this.editor = editor;
        this.area = area;
        this.layer = layer;
        long version = editor.version();
        // typing right before it pushes it along; a selection does not grow by what is typed at its end
        this.from = editor.createAnchor(version, start, Gravity.RIGHT);
        this.to = editor.createAnchor(version, end, start == end ? Gravity.RIGHT : Gravity.LEFT);
        this.place = new CaretNode("provisional-text", area, end);
        place.setShowCaret(Caret.CaretVisibility.OFF);
        area.addCaret(place);
        place.caretBoundsProperty().addListener(following);
        label.getStyleClass().add("composition");
        label.setWrapText(true);
        label.setVisible(false);
        layer.getChildren().add(label);
    }

    /** Shows {@code text} as the guess so far; line breaks as spaces, nothing for an empty text. */
    public void update(String text) {
        if (!active) {
            return;
        }
        label.setText(text.replace('\n', ' '));
        label.setFont(ScriptEditor.font());
        follow(place.getCaretBounds());
    }

    /**
     * Puts {@code text} in place of the selection it was started on, as one step for undo, and ends; whether it was
     * made (not if the script can only be read, or it has ended). The cursor goes behind it, as after typing it;
     * but if the user has written since it started, the cursor stays where the user writes.
     */
    public boolean commit(String text, ChangeOrigin origin, Optional<String> pluginId) {
        if (!active) {
            return false;
        }
        int start = Math.min(from.position(), area.getLength());
        int end = Math.max(start, Math.min(to.position(), area.getLength()));
        end(); // before the change: the selection it moves does not cancel it
        return editor.replaceAsStep(start, end, text, origin, pluginId, !userWrote);
    }

    /** Ends it without taking it over; those listening are told. */
    public void cancel() {
        if (active) {
            end();
            List.copyOf(cancelListeners).forEach(Runnable::run);
        }
    }

    /** {@code listener} runs when it is cancelled, not when it is taken over. */
    public void onCancelled(Runnable listener) {
        cancelListeners.add(listener);
    }

    public boolean isActive() {
        return active;
    }

    private void end() {
        active = false;
        from.release();
        to.release();
        place.caretBoundsProperty().removeListener(following);
        area.removeCaret(place);
        place.dispose(); // else it keeps following the text, with a position that may no longer be in it
        layer.getChildren().remove(label);
        editor.provisionalTextEnded(this);
    }

    // ---- Told by the editor ----

    /** The text changed: once the editor is done with the change, the invisible caret goes to the anchor. */
    void textChanged(ChangeOrigin changeOrigin) {
        if (changeOrigin == ChangeOrigin.TYPED || changeOrigin == ChangeOrigin.UNDO
                || changeOrigin == ChangeOrigin.REDO) {
            userWrote = true;
        }
        Platform.runLater(() -> {
            if (active) {
                place.moveTo(Math.min(to.position(), area.getLength()));
            }
        });
    }

    /** The user selected other text than the one it replaces: it is cancelled. */
    void selectionChanged(IndexRange selection) {
        if (active && selection.getLength() > 0
                && (selection.getStart() != from.position() || selection.getEnd() != to.position())) {
            cancel();
        }
    }

    /** Whether the point of the scene is on it: a click there cancels it. */
    boolean contains(double sceneX, double sceneY) {
        return active && label.isVisible() && label.localToScene(label.getBoundsInLocal()).contains(sceneX, sceneY);
    }

    /** Puts the label where the invisible caret is on the screen; hidden while that is out of sight. */
    private void follow(Optional<Bounds> caretOnScreen) {
        if (!active || caretOnScreen.isEmpty() || label.getText() == null || label.getText().isEmpty()) {
            label.setVisible(false);
            return;
        }
        Bounds local = layer.screenToLocal(caretOnScreen.get());
        if (local == null) {
            label.setVisible(false);
            return;
        }
        label.setMaxWidth(Math.max(0, layer.getWidth() - local.getMinX()));
        label.relocate(local.getMinX(), local.getMinY());
        label.setVisible(true);
    }
}
