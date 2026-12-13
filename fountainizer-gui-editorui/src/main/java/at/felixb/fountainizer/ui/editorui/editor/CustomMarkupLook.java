package at.felixb.fountainizer.ui.editorui.editor;

import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;

import java.util.Objects;
import java.util.Optional;

/**
 * Markup inside a line that a parser extension adds, with its color in the editor.
 *
 * @param markup the markup
 * @param color  a CSS color, as in {@link CustomTypeLook}; empty: the text keeps the color of its line, or that of
 *               notes if the markup is hidden
 */
public record CustomMarkupLook(InlineMarkup markup, Optional<String> color) {

    public CustomMarkupLook {
        Objects.requireNonNull(markup);
        Objects.requireNonNull(color);
    }
}
