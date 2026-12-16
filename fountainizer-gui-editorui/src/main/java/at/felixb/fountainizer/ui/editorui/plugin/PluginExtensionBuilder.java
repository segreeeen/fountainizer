package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.parser.extension.InlineMarkup;
import at.felixb.fountainizer.core.api.parser.extension.LineRule;
import at.felixb.fountainizer.core.api.parser.extension.ParserExtension;
import at.felixb.fountainizer.core.api.parser.extension.ResultProcessor;
import at.felixb.fountainizer.core.api.parser.extension.TitlePageField;
import at.felixb.fountainizer.parser.extension.ParserExtensionBuilder;
import at.felixb.fountainizer.plugin.parsing.ExtensionBuilder;

/** The builder of parser extensions a plugin gets: the parser's builder behind the plugin API. */
final class PluginExtensionBuilder implements ExtensionBuilder {

    private final ParserExtensionBuilder builder;

    PluginExtensionBuilder(String id) {
        this.builder = ParserExtensionBuilder.extension(id);
    }

    @Override
    public ExtensionBuilder lineType(CustomLineType type) {
        builder.lineType(type);
        return this;
    }

    @Override
    public ExtensionBuilder lineRule(LineRule.Place place, LineRule rule) {
        builder.lineRule(place, rule);
        return this;
    }

    @Override
    public ExtensionBuilder titlePageField(String key, TitlePageField.Place place) {
        builder.titlePageField(key, place);
        return this;
    }

    @Override
    public ExtensionBuilder inlineMarkup(String markupId, String open, String close, InlineMarkup.Style style) {
        builder.inlineMarkup(markupId, open, close, style);
        return this;
    }

    @Override
    public ExtensionBuilder resultProcessor(ResultProcessor processor) {
        builder.resultProcessor(processor);
        return this;
    }

    @Override
    public ParserExtension build() {
        return builder.build();
    }
}
