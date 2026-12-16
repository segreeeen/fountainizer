package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.core.api.parser.extension.CustomLineType;
import at.felixb.fountainizer.core.api.types.PageLayout;
import at.felixb.fountainizer.parser.extension.CustomLineTypeBuilder;
import at.felixb.fountainizer.plugin.parsing.LineTypeBuilder;
import at.felixb.fountainizer.ui.editorui.settings.ScriptPageLayout;

/** The builder of line types a plugin gets: the parser's builder behind the plugin API. */
final class PluginLineTypeBuilder implements LineTypeBuilder {

    private final CustomLineTypeBuilder builder;

    PluginLineTypeBuilder(String id, String name) {
        this.builder = CustomLineTypeBuilder.lineType(id, name);
    }

    @Override
    public LineTypeBuilder spacing(float left, float right, float before, float after,
                                   PageLayout.Alignment alignment) {
        builder.spacing(new ScriptPageLayout.Spacing(left, right, before, after, alignment));
        return this;
    }

    @Override
    public LineTypeBuilder uppercase() {
        builder.uppercase();
        return this;
    }

    @Override
    public LineTypeBuilder bold() {
        builder.bold();
        return this;
    }

    @Override
    public LineTypeBuilder italic() {
        builder.italic();
        return this;
    }

    @Override
    public LineTypeBuilder underlined() {
        builder.underlined();
        return this;
    }

    @Override
    public LineTypeBuilder printMarker() {
        builder.printMarker();
        return this;
    }

    @Override
    public CustomLineType build() {
        return builder.build();
    }
}
