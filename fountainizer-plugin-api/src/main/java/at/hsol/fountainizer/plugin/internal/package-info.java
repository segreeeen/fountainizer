/**
 * The editor's side of the observable values (plugin spec, 6.2, 6.4). Only the editor reads this package; it is not
 * part of the API for plugins.
 * <p>
 * A {@link at.hsol.fountainizer.plugin.Value} is a recipe: a source, then computations with {@code map} and
 * {@code flatMap}. Where it is shown, in a window or in the bar under one editor, the editor asks the {@link Scope}
 * of that place for its {@link Live} instance, which holds the value there and follows it. The computations run on
 * the thread of the plugin they belong to, never on the editor's thread.
 */
package at.hsol.fountainizer.plugin.internal;
