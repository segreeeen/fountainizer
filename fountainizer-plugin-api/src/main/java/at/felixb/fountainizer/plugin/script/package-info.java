/**
 * The open scripts.
 * <p>
 * {@link at.felixb.fountainizer.plugin.script.Scripts} lists them and says which one is selected. A
 * {@link at.felixb.fountainizer.plugin.script.ScriptHandle} reads a script from any thread and changes it: every change
 * names the version of the text its positions are in, so that a change made for an older text is refused rather than
 * put in the wrong place. Changes are one step for undo, like the user's own typing.
 *
 * <pre>{@code
 * context.scripts().focused().ifPresent(script -> {
 *     Snapshot now = script.snapshot();
 *     script.edit(now.version(), TextEdit.insert(now.cursor(), "(beat) "))
 *             .thenAccept(done -> {
 *                 if (!done) {
 *                     context.ui().showNotice(NoticeLevel.INFO, "The script changed meanwhile.");
 *                 }
 *             });
 * });
 * }</pre>
 */
package at.felixb.fountainizer.plugin.script;
