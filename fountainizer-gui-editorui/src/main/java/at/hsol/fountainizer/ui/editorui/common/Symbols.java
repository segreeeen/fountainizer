package at.hsol.fountainizer.ui.editorui.common;

import at.hsol.fountainizer.ui.editorui.common.Icon;

/**
 * The symbols written as characters (in buttons and labels), in one place. Drawn symbols are {@link Icon}s.
 */
public final class Symbols {

    /** Before an entry that is open: what it holds is shown below (spec, 4.28, 4.35). */
    static final String OPENED = "▾";
    /** Before an entry that is closed. */
    static final String CLOSED = "▸";
    /** To drag a bar standing upright, at its top (spec, 4.31). */
    public static final String GRIP_UPRIGHT_BAR = "⋯";
    /** To drag a bar lying across, at its start. */
    public static final String GRIP_LYING_BAR = "⋮⋮";
    /** Opens a menu below. */
    public static final String MENU = "▾";
    /** The previous match (spec, 4.32). */
    public static final String PREVIOUS = "↑";
    /** The next match. */
    public static final String NEXT = "↓";
    /** Smaller (spec, 4.21); a minus sign, not a hyphen. */
    public static final String SMALLER = "−";
    /** Larger; also a new script after the tabs (spec, 4.16). */
    public static final String PLUS = "+";

    private Symbols() {
    }

    /** The arrow before an entry that can be opened. */
    public static String arrow(boolean opened) {
        return opened ? OPENED : CLOSED;
    }
}
