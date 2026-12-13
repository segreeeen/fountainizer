package at.felixb.fountainizer.plugin.action;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;

/**
 * A keyboard shortcut: a main key with the keys held down together with it.
 *
 * <pre>{@code
 * Shortcut.of(Key.W, Modifier.SHORTCUT, Modifier.ALT)   // Ctrl+Alt+W, on a Mac Cmd+Alt+W
 * }</pre>
 *
 * <p>A shortcut must not get in the way of typing: a letter, digit or sign needs {@link Modifier#SHORTCUT} or
 * {@link Modifier#ALT} (Shift alone would only type a capital letter). Only function keys may stand alone.
 */
public record Shortcut(Key key, Set<Modifier> modifiers) {

    /** @throws IllegalArgumentException if the shortcut would get in the way of typing */
    public Shortcut {
        modifiers = Set.copyOf(modifiers);
        boolean typingIsSafe = key.isFunctionKey()
                || modifiers.contains(Modifier.SHORTCUT) || modifiers.contains(Modifier.ALT);
        if (!typingIsSafe) {
            throw new IllegalArgumentException(
                    "The shortcut " + key + " " + modifiers + " would get in the way of typing: add SHORTCUT or ALT");
        }
    }

    /**
     * {@code key} with {@code modifiers} held down, such as {@code Shortcut.of(Key.F7, Modifier.SHIFT)}.
     *
     * @throws IllegalArgumentException if the shortcut would get in the way of typing
     */
    public static Shortcut of(Key key, Modifier... modifiers) {
        Set<Modifier> set = EnumSet.noneOf(Modifier.class);
        set.addAll(List.of(modifiers));
        return new Shortcut(key, set);
    }
}
