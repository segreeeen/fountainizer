/**
 * Formats of a plugin's own in the export dialog.
 * <p>
 * An {@link at.felixb.fountainizer.plugin.export.ExportFormat} names the format and gives the
 * {@link at.felixb.fountainizer.plugin.export.ExportWriter} that turns the parsed script into the bytes of the file.
 *
 * <pre>{@code
 * context.exports().register(ExportFormat.of("line-count", "Line count", "txt",
 *         (parsed, options) -> ("Lines: " + parsed.content().getLineCount()).getBytes(StandardCharsets.UTF_8)));
 * }</pre>
 */
package at.felixb.fountainizer.plugin.export;
