package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.types.LineType;

import java.util.List;
import java.util.Optional;

/**
 * The CSS of the types of lines and the markup that parser extensions add: the style classes of their text, and the
 * rules for their color and emphasis. A class name is made from the id of the type or markup with each dot as an
 * underscore: ids have no underscores, so two of them never get the same class.
 */
final class CustomTypeStyles {

    private CustomTypeStyles() {
    }

    /** The type of {@code line} if it is a line of a type of a parser extension. */
    static Optional<CustomLineType> typeOf(Line line) {
        return line.getLineType() == LineType.CUSTOM ? line.getCustomType() : Optional.empty();
    }

    /** The class of the text of a line of {@code type}, for its color. */
    static String lineClass(CustomLineType type) {
        return "line-custom-" + name(type);
    }

    /** The class of the paragraph of a line of {@code type}, for its layout. */
    static String layoutClass(CustomLineType type) {
        return "layout-custom-" + name(type);
    }

    /** The class of the text of {@code markup}, marks included, for its color. */
    static String markupClass(InlineMarkup markup) {
        return "markup-custom-" + markup.id().replace('.', '_');
    }

    private static String name(CustomLineType type) {
        return type.id().replace('.', '_');
    }

    /**
     * The rules for the color of each type in the editor and for the emphasis it is printed with, and for the color
     * of each markup that is given one. The rules of the markup come last, so its color wins over that of the line.
     */
    static String highlightCss(List<CustomTypeLook> looks, List<CustomMarkupLook> markups) {
        StringBuilder css = new StringBuilder();
        for (CustomTypeLook look : looks) {
            CustomLineType type = look.type();
            css.append(".script-editor .").append(lineClass(type)).append(" {\n")
                    .append("    -fx-fill: ").append(look.color()).append(";\n");
            if (type.bold()) {
                css.append("    -fx-font-weight: bold;\n");
            }
            if (type.italic()) {
                css.append("    -fx-font-style: italic;\n");
            }
            if (type.underlined()) {
                css.append("    -fx-underline: true;\n");
            }
            css.append("}\n");
        }
        for (CustomMarkupLook markup : markups) {
            markup.color().ifPresent(color -> css.append(".script-editor .").append(markupClass(markup.markup()))
                    .append(" {\n").append("    -fx-fill: ").append(color).append(";\n}\n"));
        }
        return css.toString();
    }
}
