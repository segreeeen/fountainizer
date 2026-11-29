package at.hsol.fountainizer.parser;

import at.hsol.fountainizer.core.api.parser.ParserResult;

public record ParserObject(String text, ParserContent content, ParserMetaData metaData) implements ParserResult {}
