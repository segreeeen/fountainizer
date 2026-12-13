package at.felixb.fountainizer.ui.editorui.plugin;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Who keeps the JavaFX thread busy: the plugins the watchdog names, what of theirs runs and where, and the stack of
 * the JavaFX thread for the plugin's developer.
 *
 * @param plugins the ids and names of the plugins; more than one only if it cannot be told which of them it is
 * @param kind    what of the plugin runs: code in a slot, or JavaScript of a web page; empty if only its code is
 *                known to run
 * @param place   where it stands, such as the name of its pane; empty if not known
 * @param stack   the stack of the JavaFX thread
 */
record HangCulprit(Map<String, String> plugins, Optional<FxActivity.Kind> kind, String place,
                   List<StackTraceElement> stack) {

    /**
     * The modules of a plugin.
     *
     * @param id      the plugin's id
     * @param name    the plugin's name
     * @param own     the name of the plugin's own module
     * @param modules the names of all modules in its layer: its own and those of its libraries
     */
    record PluginModules(String id, String name, String own, Set<String> modules) {
    }

    HangCulprit {
        plugins = java.util.Collections.unmodifiableMap(new LinkedHashMap<>(plugins));
        stack = List.copyOf(stack);
    }

    /** Whether it is known which plugin it is. */
    boolean isCertain() {
        return plugins.size() == 1;
    }

    /**
     * Who keeps the JavaFX thread busy, from what it runs: code of a plugin on its stack names the plugin; else what
     * the editor marked as running ({@link FxActivity}); else, while it runs JavaScript, the plugins whose web pages
     * are shown. Empty if no plugin seems to be the cause, such as when the editor itself is busy.
     *
     * @param stack   the stack of the JavaFX thread, the newest call first
     * @param current what the editor marked as running, if anything
     * @param plugins the modules of the running plugins
     * @param pages   the web pages shown now
     */
    static Optional<HangCulprit> find(StackTraceElement[] stack, Optional<FxActivity.Activity> current,
                                      Collection<PluginModules> plugins, Collection<FxActivity.Activity> pages) {
        List<StackTraceElement> frames = List.of(stack);
        Optional<PluginModules> byStack = byStack(frames, plugins);
        if (byStack.isPresent()) {
            PluginModules plugin = byStack.get();
            Optional<FxActivity.Activity> marked = current.filter(activity -> activity.plugin().equals(plugin.id()));
            return Optional.of(new HangCulprit(Map.of(plugin.id(), plugin.name()),
                    marked.map(FxActivity.Activity::kind), marked.map(FxActivity.Activity::place).orElse(""),
                    frames));
        }
        if (current.isPresent()) {
            FxActivity.Activity activity = current.get();
            return Optional.of(new HangCulprit(Map.of(activity.plugin(), activity.name()),
                    Optional.of(activity.kind()), activity.place(), frames));
        }
        if (runsJavaScript(frames) && !pages.isEmpty()) {
            Map<String, String> owners = new LinkedHashMap<>();
            pages.stream().sorted(java.util.Comparator.comparing(FxActivity.Activity::name))
                    .forEach(page -> owners.putIfAbsent(page.plugin(), page.name()));
            List<String> places = pages.stream().map(FxActivity.Activity::place).distinct().toList();
            String place = owners.size() == 1 && places.size() == 1 ? places.getFirst() : "";
            return Optional.of(new HangCulprit(owners, Optional.of(FxActivity.Kind.WEB), place, frames));
        }
        return Optional.empty();
    }

    /**
     * The plugin whose code is the newest on the stack: a frame in its own module, or in a library only it has.
     */
    static Optional<PluginModules> byStack(List<StackTraceElement> frames,
                                                   Collection<PluginModules> plugins) {
        for (StackTraceElement frame : frames) {
            String module = frame.getModuleName();
            if (module == null) {
                continue;
            }
            List<PluginModules> owners = new ArrayList<>();
            for (PluginModules plugin : plugins) {
                if (plugin.own().equals(module)) {
                    return Optional.of(plugin);
                }
                if (plugin.modules().contains(module)) {
                    owners.add(plugin);
                }
            }
            if (owners.size() == 1) {
                return Optional.of(owners.getFirst());
            }
        }
        return Optional.empty();
    }

    /** Whether the stack is in the WebView, which runs JavaScript. */
    static boolean runsJavaScript(List<StackTraceElement> frames) {
        return frames.stream().anyMatch(frame -> frame.getClassName().startsWith("com.sun.webkit.")
                || frame.getClassName().startsWith("javafx.scene.web."));
    }
}
