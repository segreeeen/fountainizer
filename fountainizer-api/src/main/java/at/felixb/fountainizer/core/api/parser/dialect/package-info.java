/**
 * Dialects of Fountain. A dialect changes what Fountain's own things mean in a script: when a line is a character
 * or a transition, what a character is called, how takes, scenes and paragraphs are numbered, where the entries of the
 * title page are printed, and what the metadata hold. Whoever builds a parser chooses at most one dialect for it; a
 * parser without one reads Fountain as it is.
 * <p>
 * A dialect reads nothing itself. The parser starts a {@link at.felixb.fountainizer.core.api.parser.dialect.Session} for
 * every parse and asks it at fixed places of its one pass through the text. The session sees the lines only as
 * {@link at.felixb.fountainizer.core.api.parser.Line}, which cannot be changed; it changes them only through
 * {@link at.felixb.fountainizer.core.api.parser.dialect.CharacterEdit} and
 * {@link at.felixb.fountainizer.core.api.parser.dialect.Numbering}, which allow nothing else.
 * <p>
 * Unlike a parser extension, which only adds new kinds of lines and keys, a dialect changes the meaning of the whole
 * script for everyone who reads the result: every printer, export and plugin.
 */
package at.felixb.fountainizer.core.api.parser.dialect;
