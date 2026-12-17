package at.felixb.fountainizer.plugin.action;

import java.util.Locale;

/**
 * The editor's own actions: {@code actions().run(BuiltInAction.BOLD)} starts one for the script in front,
 * as a click in the menu or the toolbar would. Their {@link #id() ids} are the names of their shortcuts in the
 * settings, and they stay the same.
 */
public enum BuiltInAction {
    /** A new script in a new tab. */
    NEW,
    /** Asks for a file to open. */
    OPEN,
    SAVE,
    /** Asks where to save. */
    SAVE_AS,
    /** The export dialog. */
    EXPORT,
    /** The properties of the script. */
    PROPERTIES,
    /** The versions of the script. */
    VERSIONS,
    /** The list of scripts with unsaved changes. */
    UNSAVED,
    CLOSE_TAB,
    /** The settings dialog. */
    SETTINGS,
    /** Quits the editor; it asks first about unsaved changes. */
    QUIT,
    /** Bold on or off for the selection. */
    BOLD,
    ITALIC,
    UNDERLINE,
    /** A note ({@code [[ ]]}) around the selection, or none. */
    NOTE,
    /** Boneyard ({@code /* *}{@code /}) around the selection, or none. */
    BONEYARD,
    /** Makes the line a scene heading, or a line of action again. */
    HEADING,
    CHARACTER,
    TRANSITION,
    CENTERED,
    LYRICS,
    PAGE_BREAK,
    /** Every scene without a number of its own gets its counted number written into its heading. */
    FIX_SCENE_NUMBERS,
    /** Completes the name of a character, or shows the names to choose from. */
    COMPLETE_NAME,
    ZOOM_IN,
    ZOOM_OUT,
    ZOOM_RESET,
    /** Opens the search bar. */
    FIND,
    /** Opens search and replace. */
    FIND_REPLACE,
    /** Enter in the editor: a new element, which one depends on the line. */
    NEW_ELEMENT,
    /** Shift+Enter in the editor: a line break within the element. */
    NEW_LINE,
    /**
     * Tab in the editor: in a dialogue a new line of dialogue, or an empty line to a parenthetical and back;
     * elsewhere a tab.
     */
    TAB_IN_DIALOGUE,
    /** Moves the line or the selected lines up. */
    MOVE_UP,
    MOVE_DOWN,
    SCROLL_UP,
    SCROLL_DOWN,
    /** Shows what is at the cursor in the script details. */
    SHOW_IN_DETAILS,
    /** Shows or hides the toolbar. */
    TOOLBAR,
    /** Shows or hides the search bar. */
    SEARCH,
    /** Shows or hides the preview. */
    PREVIEW,
    /** Shows or hides the script details. */
    DETAILS,
    /** Puts the panes and bars back where they were at first. */
    RESET_LAYOUT,
    /** Opens the guide of the editor in a window of its own. */
    GUIDE,
    /** Opens the example script in a new tab. */
    EXAMPLE,
    /** Opens the page of changes of the editor on its website. */
    WHATS_NEW,
    /** The dialog that helps to report a problem, with the log. */
    REPORT_PROBLEM,
    /** Opens the folder of the editor's log files. */
    LOG_FOLDER,
    /** Asks the repository of the downloads for a newer version. */
    CHECK_UPDATES,
    /** The window about the editor: its version and license. */
    ABOUT;

    /** The name of its shortcut in the settings: {@code SAVE_AS} is {@code saveAs}. */
    public String id() {
        String[] words = name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder id = new StringBuilder(words[0]);
        for (int i = 1; i < words.length; i++) {
            id.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
        }
        return id.toString();
    }
}
