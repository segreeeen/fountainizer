package at.hsol.fountainizer.ui.editorui;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;

/**
 * What the dialogs and the tabs of the settings are built of, so they look alike: the gaps between their parts,
 * section titles and notes.
 */
final class DialogParts {

    /** Between fields, and around a form. */
    static final double GAP = 8;
    /** Between the rows of a form, and between the controls of a bar. */
    static final double SMALL_GAP = 6;
    /** Above a section title that follows another section. */
    static final double SECTION_GAP = 16;
    /** Before options that belong to the one above them. */
    static final double INDENT = 24;

    private DialogParts() {
    }

    /** The title of a section, in bold. */
    static Label section(String key) {
        return styled(new Label(Messages.get(key)), "settings-section");
    }

    /** A note in smaller, grey text, wrapped to the room it gets. */
    static Label note(String key) {
        return note(new Label(Messages.get(key)));
    }

    /** A label for changing notes, as {@link #note(String)}. */
    static Label note(Label label) {
        label.setWrapText(true);
        return styled(label, "settings-note");
    }

    /**
     * A note wrapped at {@code width}, as high as its lines. A wrapped label asks for the width of its whole text:
     * a dialog with it opened far too wide, and too low for the lines once wrapped.
     */
    static Label note(String key, double width) {
        Label label = note(key);
        label.setPrefWidth(width);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /** {@code node} in a grid, with the gap of a new section above it. */
    static <T extends Node> T spacedAbove(T node) {
        GridPane.setMargin(node, new Insets(SECTION_GAP, 0, 0, 0));
        return node;
    }

    /** {@code node} indented, as options that belong to the one above. */
    static <T extends Region> T indented(T node) {
        node.setPadding(new Insets(0, 0, 0, INDENT));
        return node;
    }

    private static Label styled(Label label, String styleClass) {
        label.getStyleClass().add(styleClass);
        return label;
    }
}
