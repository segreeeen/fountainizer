/**
 * Parsing text with the editor's parser, adding to the Fountain syntax with parser extensions, and marking text.
 * <p>
 * A parser extension gives lines of a type of its own, which the editor colors in the script; a plugin builds one with
 * {@link at.felixb.fountainizer.plugin.parsing.Parsing#extension(String)}. A
 * {@link at.felixb.fountainizer.plugin.parsing.Marker} marks places in the text after each parse, such as a word that is
 * missing something.
 *
 * <pre>{@code
 * context.parsing().addMarker((text, parsed) -> {
 *     List<Mark> marks = new ArrayList<>();
 *     for (int at = text.indexOf("TODO"); at >= 0; at = text.indexOf("TODO", at + 4)) {
 *         marks.add(Mark.of(at, at + 4, MarkStyle.wavy(Color.ACCENT), "Still to do"));
 *     }
 *     return marks;
 * });
 * }</pre>
 */
package at.felixb.fountainizer.plugin.parsing;
