package at.felixb.fountainizer.parser;

import at.felixb.fountainizer.core.api.parser.ParserResult;

public record ParserObject(String text, ParserContent content, ParserMetaData metaData) implements ParserResult {}
