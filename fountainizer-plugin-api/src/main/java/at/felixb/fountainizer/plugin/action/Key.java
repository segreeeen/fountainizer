package at.felixb.fountainizer.plugin.action;

/**
 * The main key of a {@link Shortcut}. These are the keys that are the same on every keyboard layout the editor
 * supports; keys that move around between layouts (such as {@code ü} or {@code #}) are left out on purpose.
 */
public enum Key {
    A, B, C, D, E, F, G, H, I, J, K, L, M, N, O, P, Q, R, S, T, U, V, W, X, Y, Z,
    DIGIT_0, DIGIT_1, DIGIT_2, DIGIT_3, DIGIT_4, DIGIT_5, DIGIT_6, DIGIT_7, DIGIT_8, DIGIT_9,
    F1, F2, F3, F4, F5, F6, F7, F8, F9, F10, F11, F12,
    ENTER, ESCAPE, SPACE, TAB, BACKSPACE, DELETE, INSERT,
    UP, DOWN, LEFT, RIGHT, HOME, END, PAGE_UP, PAGE_DOWN,
    PLUS, MINUS, COMMA, PERIOD;

    /** Whether the key is a function key; only these may be a shortcut without Shortcut or Alt. */
    public boolean isFunctionKey() {
        return compareTo(F1) >= 0 && compareTo(F12) <= 0;
    }
}
