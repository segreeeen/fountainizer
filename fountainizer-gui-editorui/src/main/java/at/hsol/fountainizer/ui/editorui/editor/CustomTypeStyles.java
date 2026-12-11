package at.hsol.fountainizer.ui.editorui.editor;

import at.hsol.fountainizer.core.api.parser.Line;
import at.hsol.fountainizer.core.api.parser.extension.CustomLineType;
import at.hsol.fountainizer.core.api.types.LineType;
import at.hsol.fountainizer.core.api.types.PageLayout;

import java.util.List;
import java.util.Optional;

/**
 * The CSS of the types of lines that parser extensions add: the style classes of their lines, and the rules for their
 * color and emphasis. A class name is made from the id of the type with each dot as an underscore: ids have no
 * underscores, so two types never get the same class.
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

    private static String name(CustomLineType type) {
        return type.id().replace('.', '_');
    }

    /** The rules for the color of each type in the editor, and for the emphasis it is printed with. */
    static String highlightCss(List<CustomTypeLook> looks) {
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
        return css.toString();
    }

    /**
     * The spacing of the lines of {@code type} in the print, the same as {@link PageLayout#spacing(Line)} gives for
     * them: the spacing the layout has for the type, else the default of the type, else the spacing of action.
     */
    static PageLayout.Spacing spacing(PageLayout layout, CustomLineType type) {
        PageLayout.Spacing changed = layout.customSpacings().get(type.id());
        if (changed != null) {
            return changed;
        }
        return type.spacing().orElseGet(() -> layout.spacing(LineType.ACTION));
    }
}
