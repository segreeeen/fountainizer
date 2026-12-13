package at.felixb.fountainizer.ui.editorui.script;

import at.felixb.fountainizer.core.api.parser.ParserResult;

/** A text of a script, the version of the editor's text it is, and the result of parsing it. */
public record ParsedScript(String text, long version, ParserResult parsed) {
}
