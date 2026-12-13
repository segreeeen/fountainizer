/**
 * The building blocks for a plugin's own components: arranging, showing, entering, lists and
 * tables. A plugin puts them together into a {@link at.felixb.fountainizer.plugin.component.Component}; the editor
 * builds it in every window, in its own look, and keeps it up to date. There is no JavaFX here.
 * <p>
 * Every building block is immutable: methods named {@code with...} give a changed copy. What changes while the
 * component is shown comes from {@link at.felixb.fountainizer.plugin.Value}s, and what the user enters goes into
 * {@link at.felixb.fountainizer.plugin.Variable}s.
 *
 * <pre>{@code
 * Variable<String> name = context.createVariable("");
 * Component greeting = Column.of(
 *         Text.heading("Greeting"),
 *         TextField.of(name).withPrompt("Name"),
 *         Text.of(name.map(text -> "Hello, " + text)))
 *         .withPadding(Gap.MEDIUM);
 * }</pre>
 */
package at.felixb.fountainizer.plugin.component;
