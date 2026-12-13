package at.example.sounds;

import at.felixb.fountainizer.core.api.parser.Line;
import at.felixb.fountainizer.core.api.parser.ParserResult;
import at.felixb.fountainizer.core.api.types.LineType;
import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.Value;
import at.felixb.fountainizer.plugin.component.Item;
import at.felixb.fountainizer.plugin.component.ItemList;
import at.felixb.fountainizer.plugin.ui.View;

import java.text.MessageFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.ResourceBundle;

/**
 * A view in the script details: every sound and every piece of music of the script in front, with its scene. A click
 * on an entry moves the cursor to its line.
 * <p>
 * The list is a {@link Value} made from the editor's parse result of the script in front: the editor computes it on
 * the plugin's thread whenever the script is parsed anew or another script comes to the front, and shows it. The
 * plugin never builds or updates the list itself.
 */
final class SoundList {

    private final PluginContext context;
    private final ResourceBundle messages;

    SoundList(PluginContext context) {
        this.context = context;
        this.messages = context.messages();
    }

    void start() {
        Value<List<Item>> items = context.scripts().selectedParserResult()
                .map(result -> result.map(this::items).orElse(List.of()));
        context.ui().addDetailsView(View.builder("sounds")
                .setName(messages.getString("view.sounds"))
                .setIcon(SoundsPlugin.ICON)
                .showComponent(ItemList.of(items).withPlaceholder(messages.getString("view.empty")))
                .build());
    }

    /** The entries for the sounds and music of {@code result}, in the order of the script. */
    List<Item> items(ParserResult result) {
        List<Item> items = new ArrayList<>();
        String scene = messages.getString("item.noScene");
        for (Line line : result.content()) {
            if (line.getLineType() == LineType.HEADING) {
                scene = line.getText().strip();
            } else if (SoundLines.isSound(line) || SoundLines.isMusic(line)) {
                String kind = messages.getString(SoundLines.isSound(line) ? "item.sound" : "item.music");
                String text = line.getText().strip();
                items.add(Item.of(text.isEmpty() ? messages.getString("item.empty") : text)
                        .withDetail(MessageFormat.format(messages.getString("item.detail"), kind, scene))
                        .withColor(SoundLines.COLORS.get(SoundLines.isSound(line)
                                ? SoundLines.SOUND.id() : SoundLines.MUSIC.id()))
                        .withLine(line.getLineNr()));
            }
        }
        return items;
    }
}
