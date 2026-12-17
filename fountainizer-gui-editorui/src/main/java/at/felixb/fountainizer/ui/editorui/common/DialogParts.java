package at.felixb.fountainizer.ui.editorui.common;

import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Region;

/**
 * What the dialogs and the tabs of the settings are built of, so they look alike: the gaps between their parts,
 * section titles and notes.
 */
public final class DialogParts {

    /** Between fields, and around a form. */
    public static final double GAP = 8;
    /** Between the rows of a form, and between the controls of a bar. */
    public static final double SMALL_GAP = 6;
    /** Above a section title that follows another section. */
    static final double SECTION_GAP = 16;
    /** Before options that belong to the one above them. */
    public static final double INDENT = 24;

    private DialogParts() {
    }

    /** The title of a section, in bold. */
    public static Label section(MessageKey key) {
        return section(Messages.get(key));
    }

    /** A title above a section, for a title that is not one of the editor's texts (a plugin's name, for example). */
    public static Label section(String title) {
        return styled(new Label(title), "settings-section");
    }

    /** A note in smaller, grey text, wrapped to the room it gets. */
    public static Label note(MessageKey key) {
        return note(new Label(Messages.get(key)));
    }

    /** A label for changing notes, as {@link #note(String)}. */
    public static Label note(Label label) {
        label.setWrapText(true);
        return styled(label, "settings-note");
    }

    /** A note wrapped at {@code width}, as high as its lines; see {@link #wrapped(Label, double)}. */
    public static Label note(MessageKey key, double width) {
        return wrapped(note(key), width);
    }

    /** {@code text} wrapped at {@code width}, as high as its lines; see {@link #wrapped(Label, double)}. */
    public static Label wrapped(String text, double width) {
        return wrapped(new Label(text), width);
    }

    /**
     * {@code label} wrapped at {@code width}, as high as its lines. A wrapped label asks for the width of its whole
     * text: a dialog with it opened far too wide, and too low for the lines once wrapped, which cut its text off.
     */
    public static Label wrapped(Label label, double width) {
        label.setWrapText(true);
        label.setPrefWidth(width);
        label.setMinHeight(Region.USE_PREF_SIZE);
        return label;
    }

    /** {@code node} in a grid, with the gap of a new section above it. */
    public static <T extends Node> T spacedAbove(T node) {
        GridPane.setMargin(node, new Insets(SECTION_GAP, 0, 0, 0));
        return node;
    }

    /** {@code node} indented, as options that belong to the one above. */
    public static <T extends Region> T indented(T node) {
        node.setPadding(new Insets(0, 0, 0, INDENT));
        return node;
    }

    private static Label styled(Label label, String styleClass) {
        label.getStyleClass().add(styleClass);
        return label;
    }
}
