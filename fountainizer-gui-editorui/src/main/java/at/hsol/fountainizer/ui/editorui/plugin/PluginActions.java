package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.Registration;
import at.hsol.fountainizer.plugin.Value;
import at.hsol.fountainizer.plugin.Variable;
import at.hsol.fountainizer.plugin.action.Action;
import at.hsol.fountainizer.plugin.action.ActionContext;
import at.hsol.fountainizer.plugin.action.Actions;
import at.hsol.fountainizer.plugin.action.Place;
import at.hsol.fountainizer.plugin.internal.Scope;
import at.hsol.fountainizer.plugin.internal.Values;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.extension.Origin;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.settings.Command;
import at.hsol.fountainizer.ui.editorui.settings.Shortcuts;
import at.hsol.fountainizer.ui.editorui.window.ActionTarget;
import at.hsol.fountainizer.ui.editorui.window.Extensions;
import at.hsol.fountainizer.ui.editorui.window.MenuEntry;
import at.hsol.fountainizer.ui.editorui.window.Menus;
import at.hsol.fountainizer.ui.editorui.window.Notices;
import at.hsol.fountainizer.ui.editorui.window.ToolbarEntry;
import at.hsol.fountainizer.ui.editorui.window.WindowAction;
import javafx.beans.property.BooleanProperty;
import javafx.beans.property.SimpleBooleanProperty;
import javafx.beans.value.ObservableValue;
import javafx.scene.input.KeyCombination;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Consumer;
import java.util.function.Function;

/**
 * The actions of one plugin (plugin spec, 7.1), made into actions of the editor: in the menus and the toolbar where
 * the plugin wants them, with a shortcut that can be changed in the settings, in a section of the plugin. What the
 * action does runs on the plugin's thread; whether it can be used is computed there too, for each window and script.
 */
final class PluginActions implements Actions {

    private final RunningPlugin plugin;
    private final Command.Section section;
    /** Made on the JavaFX thread, with the first action there. */
    private PluginsMenuEntries pluginsMenu;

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
                .orElseGet(() -> running(command, action))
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
        return WindowAction.running(command, action.name(), target -> {
            ActionContext context = plugin.sources().contextNow(target.script());
            plugin.thread().execute(() -> onRun.accept(context));
        });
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

    /** The entries of the plugin in the menu "Plugins"; on the JavaFX thread. */
    private PluginsMenuEntries pluginsMenu() {
        if (pluginsMenu == null) {
            pluginsMenu = new PluginsMenuEntries(plugin.extensions().menus(), plugin.origin(), plugin.info().name());
        }
        return pluginsMenu;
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
            added.add(switch (place) {
                case FILE_MENU -> extensions.menus().add(origin, Menus.FILE, new MenuEntry.ActionItem(windowAction));
                case EDIT_MENU -> extensions.menus().add(origin, Menus.EDIT, new MenuEntry.ActionItem(windowAction));
                case VIEW_MENU -> extensions.menus().add(origin, Menus.VIEW, new MenuEntry.ActionItem(windowAction));
                case PLUGINS_MENU -> pluginsMenu().add(windowAction);
                case EDITOR_CONTEXT_MENU ->
                        extensions.menus().add(origin, Menus.EDITOR_CONTEXT, new MenuEntry.ActionItem(windowAction));
                case TAB_CONTEXT_MENU ->
                        extensions.menus().add(origin, Menus.TAB_CONTEXT, new MenuEntry.ActionItem(windowAction));
                case TOOLBAR -> extensions.addToToolbar(origin,
                        new ToolbarEntry.ActionButton(windowAction, action.name(), null));
            });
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
