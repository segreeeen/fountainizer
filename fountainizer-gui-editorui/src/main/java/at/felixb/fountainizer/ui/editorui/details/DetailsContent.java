package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import javafx.scene.Node;

/** What a view of the script details shows in one window ({@link DetailsView}). */
public interface DetailsContent {

    Node node();

    /** Shows what there is to know about {@code document}, the script in front; nothing for null. */
    default void follow(ScriptDocument document) {
    }

    /** The view is gone from this window: what follows values stops. */
    default void dispose() {
    }
}
