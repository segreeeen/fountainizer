package at.hsol.fountainizer.plugin.action;

import at.hsol.fountainizer.core.api.parser.ParserResult;
import at.hsol.fountainizer.plugin.component.Item;

import java.util.Optional;

/**
 * What an action is started for (spec 7.1): from the menu bar, the toolbar or with its shortcut, the script in the
 * selected tab of the window; from the context menu of a tab, the script of that tab. The editor makes it.
 */
public interface ActionContext {

    /** Whether there is a script: false in a window without tabs. */
    boolean hasScript();

    /**
     * The script as the parser last understood it: which line is dialogue, which is action and so on. Empty if there
     * is no script, or if the editor has not parsed it yet.
     */
    Optional<ParserResult> parsedScript();

    /** The entry of a list whose context menu the action was chosen in ({@code ItemList.withItemActions}). */
    default Optional<Item> item() {
        return Optional.empty();
    }
}
