package at.felixb.fountainizer.plugin.script;

import at.felixb.fountainizer.plugin.ui.Icon;

import java.util.Objects;

/**
 * What the tab of a script from a {@link DocumentSource} shows besides its title.
 *
 * @param icon    shown before the title, such as a symbol for "shared"
 * @param tooltip shown when the mouse rests on the tab
 */
public record TabMark(Icon icon, String tooltip) {

    public TabMark {
        Objects.requireNonNull(icon);
        Objects.requireNonNull(tooltip);
    }
}
