package at.felixb.fountainizer.plugin.component;

import at.felixb.fountainizer.plugin.action.Action;
import at.felixb.fountainizer.plugin.ui.Icon;

import java.util.Objects;
import java.util.Optional;

/**
 * A button that runs code of the plugin when clicked, or one of its actions.
 *
 * <pre>{@code
 * Button.of("Invite", () -> invite());   // runs on the plugin's thread
 * Button.of(downloadModel);              // an action the plugin has added: its name, symbol and state
 * }</pre>
 */
public final class Button implements Component {

    private final String text;
    private final Icon icon;
    private final Runnable onClick;
    private final Action action;

    private Button(String text, Icon icon, Runnable onClick, Action action) {
        this.text = text;
        this.icon = icon;
        this.onClick = onClick;
        this.action = action;
    }

    /** A button with {@code text} that calls {@code onClick} on the plugin's thread. */
    public static Button of(String text, Runnable onClick) {
        return new Button(Objects.requireNonNull(text), null, Objects.requireNonNull(onClick), null);
    }

    /**
     * A button for an action of the plugin, with its name and symbol. It runs the action for the script in front,
     * and it is greyed out while the action is. The plugin must have registered the action ({@code Actions.register});
     * otherwise the button stays greyed out. Only actions with {@code onRun} fit a button.
     *
     * @throws IllegalArgumentException if the action is held or a toggle
     */
    public static Button of(Action action) {
        if (Objects.requireNonNull(action).onRun().isEmpty()) {
            throw new IllegalArgumentException("A button runs an action with onRun; " + action.id() + " has none");
        }
        return new Button(action.name(), action.icon().orElse(null), null, action);
    }

    /** The same, with {@code icon} in front of the text. */
    public Button withIcon(Icon icon) {
        return new Button(text, Objects.requireNonNull(icon), onClick, action);
    }

    /** The text on the button. */
    public String text() {
        return text;
    }

    /** The symbol in front of the text, if it has one. */
    public Optional<Icon> icon() {
        return Optional.ofNullable(icon);
    }

    /** What it calls, unless it runs an action. */
    public Optional<Runnable> onClick() {
        return Optional.ofNullable(onClick);
    }

    /** The action it runs, unless it calls {@link #onClick()}. */
    public Optional<Action> action() {
        return Optional.ofNullable(action);
    }
}
