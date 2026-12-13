package at.felixb.fountainizer.ui.editorui.editor;

import java.util.List;

/** A piece of text of the given length that is shown with the given CSS style classes. */
public record StyledSpan(int length, List<String> styles) {
}
