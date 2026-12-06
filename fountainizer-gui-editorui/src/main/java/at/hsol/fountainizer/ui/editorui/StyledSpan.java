package at.hsol.fountainizer.ui.editorui;

import java.util.List;

/** A piece of text of the given length that is shown with the given CSS style classes. */
record StyledSpan(int length, List<String> styles) {
}
