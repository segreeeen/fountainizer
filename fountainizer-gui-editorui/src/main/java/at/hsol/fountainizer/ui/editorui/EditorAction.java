package at.hsol.fountainizer.ui.editorui;

import javafx.scene.input.KeyCombination;

import java.util.Locale;

/** What the toolbar over the editor does (spec, 4.12), with the shortcut each action has by default. */
enum EditorAction {

    BOLD("Shortcut+B"),
    ITALIC("Shortcut+I"),
    UNDERLINE("Shortcut+U"),
    NOTE(null),
    BONEYARD(null),
    HEADING(null),
    CHARACTER(null),
    TRANSITION(null),
    CENTERED(null),
    LYRICS(null),
    PAGE_BREAK(null);

    private final String defaultShortcut;

    EditorAction(String defaultShortcut) {
        this.defaultShortcut = defaultShortcut;
    }

    /** The shortcut; null if the action has none. */
    KeyCombination shortcut() {
        return defaultShortcut == null ? null : KeyCombination.valueOf(defaultShortcut);
    }

    /** {@code PAGE_BREAK} is {@code action.pageBreak}; with ".tip" the tooltip. */
    String messageKey() {
        String[] words = name().toLowerCase(Locale.ROOT).split("_");
        StringBuilder key = new StringBuilder("action.").append(words[0]);
        for (int i = 1; i < words.length; i++) {
            key.append(Character.toUpperCase(words[i].charAt(0))).append(words[i].substring(1));
        }
        return key.toString();
    }
}
