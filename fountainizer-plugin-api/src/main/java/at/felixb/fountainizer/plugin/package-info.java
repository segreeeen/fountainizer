/**
 * The basics of a plugin: {@link at.felixb.fountainizer.plugin.Plugin} and its
 * {@link at.felixb.fountainizer.plugin.PluginContext}, observable values, and registrations.
 * <p>
 * The editor calls {@link at.felixb.fountainizer.plugin.Plugin#start} once, on the plugin's own thread. Everything the
 * plugin adds goes through the context it gets there: actions, views, settings, parser extensions, export formats.
 * What it shows follows {@link at.felixb.fountainizer.plugin.Value}s: when a value changes, the editor shows the new one
 * in every window. A {@link at.felixb.fountainizer.plugin.Variable} is a value the plugin sets itself. What the plugin
 * adds stays until it closes the {@link at.felixb.fountainizer.plugin.Registration} or the plugin stops.
 *
 * <pre>{@code
 * public final class ClickCounter implements Plugin {
 *
 *     @Override
 *     public void start(PluginContext context) {
 *         Variable<Integer> clicks = context.createVariable(0);
 *         context.ui().addStatusItem(StatusItem.builder("clicks")
 *                 .showText(clicks.map(count -> count + " clicks"))
 *                 .build());
 *         context.actions().register(Action.builder("count")
 *                 .setName("Count")
 *                 .showIn(Place.PLUGINS_MENU)
 *                 .onRun(action -> clicks.set(clicks.get() + 1))
 *                 .build());
 *     }
 * }
 * }</pre>
 */
package at.felixb.fountainizer.plugin;
