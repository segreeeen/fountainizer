package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;

/**
 * A type of lines that a parser extension adds, with its color in the editor.
 *
 * @param type  the type
 * @param color a CSS color: a color of the palette by its looked-up name, such as {@code -fe-transition}, so that it
 *              changes with the palette, or a fixed one, such as {@code #3a7bd5}
 */
public record CustomTypeLook(CustomLineType type, String color) {
}
