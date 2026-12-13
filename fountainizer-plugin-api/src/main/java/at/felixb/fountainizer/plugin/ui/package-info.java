/**
 * What a plugin adds to the windows: views, menus, the bar under the editor, dialogs and notices.
 * <p>
 * A {@link at.felixb.fountainizer.plugin.ui.View} is shown as a pane of its own or as a tab in the script details. A
 * {@link at.felixb.fountainizer.plugin.ui.StatusItem} shows a short text in the bar under the editor. Dialogs and
 * questions answer with a {@link java.util.concurrent.CompletableFuture}, completed on the plugin's thread.
 *
 * <pre>{@code
 * Value<List<Item>> scenes = context.scripts().selectedScript().map(script -> script
 *         .map(chosen -> chosen.outline().scenes().stream()
 *                 .map(scene -> Item.of(scene.heading()).withLine(scene.line()))
 *                 .toList())
 *         .orElse(List.of()));
 * context.ui().addDetailsView(View.builder("scenes")
 *         .setName("Scenes")
 *         .showItems(scenes)
 *         .build());
 * }</pre>
 */
package at.felixb.fountainizer.plugin.ui;
