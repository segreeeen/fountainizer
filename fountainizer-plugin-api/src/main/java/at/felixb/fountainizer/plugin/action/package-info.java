/**
 * Actions: menu entries, toolbar buttons and shortcuts of a plugin.
 * <p>
 * An {@link at.felixb.fountainizer.plugin.action.Action} is built once and registered with
 * {@link at.felixb.fountainizer.plugin.action.Actions#register}. It appears in every window, at the
 * {@link at.felixb.fountainizer.plugin.action.Place}s it names, and the user can change its shortcut in the settings. It
 * either runs code or switches a {@link at.felixb.fountainizer.plugin.Variable} on and off.
 *
 * <pre>{@code
 * context.actions().register(Action.builder("insert-sound")
 *         .setName("Insert sound")
 *         .setDefaultShortcut(Shortcut.of(Key.F7))
 *         .showIn(Place.EDIT_MENU, Place.EDITOR_CONTEXT_MENU)
 *         .enabledWhen(ActionContext::hasScript)
 *         .onRun(action -> context.scripts().focused().ifPresent(script -> script.insertAtCursor("SOUND: ")))
 *         .build());
 * }</pre>
 */
package at.felixb.fountainizer.plugin.action;
