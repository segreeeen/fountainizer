package at.felixb.fountainizer.ui.editorui.print;

import at.felixb.fountainizer.core.api.types.TextEmphasis;
import at.felixb.fountainizer.ui.editorui.common.DialogParts;
import at.felixb.fountainizer.ui.editorui.common.MessageKey;
import at.felixb.fountainizer.ui.editorui.common.Messages;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Region;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

/**
 * The export settings of a script in a dialog that holds them: a button that opens the dialog of the export settings
 * ({@link ExportOptionsDialog}) and what is chosen in a few words beside it. The settings are the same wherever the
 * button is; the dialog it is in decides when they become the script's.
 */
final class ExportOptionsChoice {

    private static final double SUMMARY_WIDTH = 320;

    private final Button button = new Button(Messages.get(MessageKey.EXPORT_OPTIONS));
    private final Label summary = DialogParts.note(new Label());
    private ScriptOptions options;

    /**
     * Starts with {@code options}; {@code characters} gives the characters of the script, for those to mark.
     */
    ExportOptionsChoice(ScriptOptions options, Supplier<List<String>> characters) {
        summary.setPrefWidth(SUMMARY_WIDTH);
        summary.setMinHeight(Region.USE_PREF_SIZE);
        show(options);
        button.setOnAction(event -> ExportOptionsDialog.ask(button.getScene().getWindow(), this.options,
                characters.get()).ifPresent(this::show));
    }

    private void show(ScriptOptions chosen) {
        options = chosen;
        summary.setText(summary(chosen));
    }

    /** The settings as chosen. */
    ScriptOptions options() {
        return options;
    }

    Node node() {
        HBox row = new HBox(DialogParts.GAP, button, summary);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    /** What is chosen, in a few words: "Titelseite · Figurenseite · Nummern: Seiten, Takes". */
    static String summary(ScriptOptions options) {
        List<String> parts = new ArrayList<>();
        if (options.titlePage()) {
            parts.add(Messages.get(MessageKey.EXPORT_TITLE_PAGE));
        }
        if (options.characterPage()) {
            parts.add(Messages.get(MessageKey.EXPORT_CHARACTER_PAGE));
        }
        parts.add(Messages.get(MessageKey.EXPORT_SUMMARY_NUMBERS, new Numbering(
                options.pageNumbers(), options.takeNumbers(), options.numbered()).summary()));
        Map<TextEmphasis, MessageKey> names = Map.of(TextEmphasis.BOLD, MessageKey.EXPORT_NAMES_BOLD,
                TextEmphasis.ITALIC, MessageKey.EXPORT_NAMES_ITALIC,
                TextEmphasis.UNDERLINE, MessageKey.EXPORT_NAMES_UNDERLINE);
        List<String> style = List.of(TextEmphasis.values()).stream().filter(options.characterStyle()::contains)
                .map(emphasis -> Messages.get(names.get(emphasis))).toList();
        if (!style.isEmpty()) {
            parts.add(Messages.get(MessageKey.EXPORT_SUMMARY_NAMES, String.join(", ", style)));
        }
        if (options.singleBlankLines()) {
            parts.add(Messages.get(MessageKey.EXPORT_SUMMARY_BLANK_LINES));
        }
        if (!options.highlight().isEmpty()) {
            parts.add(Messages.get(MessageKey.EXPORT_SUMMARY_HIGHLIGHT, options.highlight()));
        }
        return String.join(" · ", parts);
    }
}
