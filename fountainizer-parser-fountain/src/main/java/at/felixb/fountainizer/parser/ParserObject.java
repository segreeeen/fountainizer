package at.felixb.fountainizer.parser;

/** The text, the content and what the parser keeps for the metadata, as they pass through the parser. */
public record ParserObject(String text, ParserContent content, ParserMetaData metaData) {}
