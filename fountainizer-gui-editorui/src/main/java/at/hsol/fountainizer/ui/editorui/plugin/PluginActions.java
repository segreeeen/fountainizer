package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.Value;
import at.hsol.fountainizer.plugin.Variable;
import at.hsol.fountainizer.plugin.action.Action;
import at.hsol.fountainizer.plugin.action.ActionContext;
import at.hsol.fountainizer.plugin.action.Actions;
import at.hsol.fountainizer.plugin.action.BuiltInAction;
import at.hsol.fountainizer.plugin.action.Place;
import at.hsol.fountainizer.plugin.internal.Scope;
import at.hsol.fountainizer.plugin.internal.Values;
import at.hsol.fountainizer.ui.editorui.common.Icon;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.extension.Origin;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.settings.Command;
import at.hsol.fountainizer.ui.editorui.settings.EditorAction;
import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import at.hsol.fountainizer.ui.editorui.window.ActionTarget;
import at.hsol.fountainizer.ui.editorui.window.Extensions;
import at.hsol.fountainizer.ui.editorui.window.MenuEntry;
import at.hsol.fountainizer.ui.editorui.window.Notices;
import at.hsol.fountainizer.ui.editorui.window.ToolbarEntry;
import at.hsol.fountainizer.ui.editorui.window.WindowAction;
import javafx.application.Platform;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ObservableValue;
import javafx.scene.Node;
import javafx.scene.input.KeyCombination;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * The actions of one plugin (plugin spec, 7.1), made into actions of the editor: in the menus and the toolbar where
 * the plugin wants them, with a shortcut that can be changed in the settings, in a section of the plugin. What the
 * action does runs on the plugin's thread; whether it can be used is computed there too, for each window and script.
 */
final class PluginActions implements Actions {

    private final RunningPlugin plugin;
    private final Command.Section section;

    PluginActions(RunningPlugin plugin) {
        this.plugin = plugin;
        this.section = new Command.Section("plugin." + plugin.info().id(),
                Messages.get(MessageKey.PLUGIN_SECTION, plugin.info().name()));
    }

    @Override
    public Registration register(Action action) {
        PluginCommand command = new PluginCommand("plugin." + plugin.info().id() + "." + action.id(), action.name(),
                section, action.defaultShortcut().map(PluginCommand::keys));
        List<Registration> following = new ArrayList<>();
        WindowAction windowAction = action.toggle()
                .map(toggle -> switching(command, action.name(), toggle, following))
                .orElseGet(() -> action.isHeld() ? held(command, action) : running(command, action))
                .enabledWhen(enabled(action));
        Registration added = plugin.parts().add(() -> addToEditor(command, windowAction, action));
        return () -> {
            added.close();
            following.forEach(Registration::close);
        };
    }

    /** An action that switches the plugin's variable; the variable and the menus show the same state. */
    private static WindowAction switching(Command command, String name, Variable<Boolean> toggle,
                                          List<Registration> following) {
        BooleanProperty state = new SimpleBooleanProperty(Boolean.TRUE.equals(toggle.get()));
        following.add(OnFx.follow(Scope.GLOBAL.live(toggle), on -> state.set(Boolean.TRUE.equals(on))));
        state.addListener((observable, wasOn, on) -> {
            if (!on.equals(toggle.get())) {
                toggle.set(on); // the plugin learns of it on its own thread
            }
        });
        return WindowAction.switching(command, name, window -> state);
    }

    /** An action that runs the plugin's code on its thread, with what the action is for. */
    private WindowAction running(Command command, Action action) {
        Consumer<ActionContext> onRun = action.onRun().orElseThrow();
        return WindowAction.running(command, action.name(), target -> runOnPluginThread(onRun, target));
    }

    /** An action whose pressing and releasing run the plugin's code; either may do nothing. */
    private WindowAction held(Command command, Action action) {
        Optional<Consumer<ActionContext>> onPress = action.onPress();
        Optional<Consumer<ActionContext>> onRelease = action.onRelease();
        return WindowAction.held(command, action.name(),
                target -> onPress.ifPresent(handler -> runOnPluginThread(handler, target)),
                target -> onRelease.ifPresent(handler -> runOnPluginThread(handler, target)));
    }

    /** Runs {@code handler} on the plugin's thread, with what the action is for as it is now. */
    private void runOnPluginThread(Consumer<ActionContext> handler, ActionTarget target) {
        ActionContext context = plugin.sources().contextNow(target.script());
        plugin.thread().execute(() -> handler.accept(context));
    }

    @Override
    public void run(BuiltInAction action) {
        EditorAction editorAction = editorAction(action);
        Platform.runLater(() -> plugin.sources().frontWindow().ifPresent(window -> {
            ActionTarget target = ActionTarget.inFront(window);
            plugin.extensions().action(editorAction.id()).ifPresentOrElse(
                    windowAction -> windowAction.run(target),
                    () -> target.script().ifPresent(script -> script.run(editorAction))); // one on the text
        }));
    }

    /** The editor's action of the same name; the two lists are the same, as a test makes sure. */
    static EditorAction editorAction(BuiltInAction action) {
        return EditorAction.valueOf(action.name());
    }

    /**
     * Whether the action can be used for a target: the plugin's condition, computed on its thread for the place of
     * the target. Until it is computed, the action can be used.
     */
    private Function<ActionTarget, ObservableValue<Boolean>> enabled(Action action) {
        Value<Boolean> condition = Values.scoped(plugin.thread(), Scope.GLOBAL, plugin.sources()::actionContext)
                .map(context -> action.enabledWhen().test(context));
        Map<Scope, BooleanProperty> byScope = new WeakHashMap<>(); // used on the JavaFX thread only
        return target -> byScope.computeIfAbsent(scopeOf(target), scope -> {
            BooleanProperty enabled = new SimpleBooleanProperty(true);
            OnFx.follow(scope.live(condition), value -> enabled.set(!Boolean.FALSE.equals(value)));
            return enabled;
        });
    }

    /** For the script in front of a window, the window's scope; for one script, the script's own. */
    private static Scope scopeOf(ActionTarget target) {
        if (target.isInFront()) {
            return target.window().scope();
        }
        return target.script().map(ScriptDocument::scope).orElse(target.window().scope());
    }

    /** Makes the action's symbol for a button in the toolbar, drawn as the editor's own; null without one. */
    private static Supplier<Node> symbol(Action action) {
        return action.icon().<Supplier<Node>>map(icon -> {
            List<Icon.Part> parts = icon.paths().stream()
                    .map(path -> new Icon.Part(path.svg(), switch (path.role()) {
                        case FRAME -> Icon.Role.FRAME;
                        case ACCENT -> Icon.Role.ACCENT;
                        case LINE -> Icon.Role.LINE;
                    }))
                    .toList();
            return () -> Icon.draw(parts);
        }).orElse(null);
    }

    /** Adds the action to the editor's registers; on the JavaFX thread. */
    private at.hsol.fountainizer.ui.editorui.extension.Registration addToEditor(PluginCommand command,
                                                                              WindowAction windowAction,
                                                                              Action action) {
        Origin origin = plugin.origin();
        Extensions extensions = plugin.extensions();
        List<at.hsol.fountainizer.ui.editorui.extension.Registration> added = new ArrayList<>();
        added.add(extensions.addAction(origin, windowAction));
        for (Place place : action.places()) {
            if (place == Place.TOOLBAR) {
                added.add(extensions.addToToolbar(origin,
                        new ToolbarEntry.ActionButton(windowAction, action.name(), null, symbol(action))));
            } else {
                added.add(plugin.menus().add(place, new MenuEntry.ActionItem(windowAction)));
            }
        }
        Shortcuts.Added withShortcut = Shortcuts.current().withCommand(command, plugin.savedSettings());
        Shortcuts.use(withShortcut.shortcuts());
        withShortcut.defaultTakenBy().ifPresent(other -> plugin.showNotice(Notices.Level.WARNING,
                Messages.get(MessageKey.PLUGIN_SHORTCUT_TAKEN, action.name(), plugin.info().name(),
                        command.defaultShortcut().map(KeyCombination::getDisplayText).orElse(""))));
        added.add(() -> Shortcuts.use(Shortcuts.current().withoutCommand(command.id())));
        return () -> added.reversed().forEach(at.hsol.fountainizer.ui.editorui.extension.Registration::close);
    }
}
