package at.hsol.fountainizer.ui.editorui.print;

import at.hsol.fountainizer.core.api.types.CharacterPageDetail;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import javafx.beans.binding.Bindings;
import javafx.beans.value.ObservableBooleanValue;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.CheckBox;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * "mit: ☐ Geschlecht ☐ Eigenschaften ☐ Hintergrund": what the character page prints of each character besides name
 * and takes (spec, 4.17, 6.9), in the script properties and the export dialog; only while the character page is
 * printed.
 */
final class CharacterDetailsChoice {

    private final Map<CharacterPageDetail, CheckBox> boxes = new EnumMap<>(CharacterPageDetail.class);
    private final HBox node;

    CharacterDetailsChoice(double gap, double indent, ObservableBooleanValue characterPage) {
        node = new HBox(gap, new Label(Messages.get(MessageKey.EXPORT_CHARACTER_DETAILS)));
        Stream.of(CharacterPageDetail.values()).forEach(detail -> {
            CheckBox box = new CheckBox(Messages.get(messageKey(detail)));
            box.disableProperty().bind(Bindings.not(characterPage));
            boxes.put(detail, box);
            node.getChildren().add(box);
        });
        node.setAlignment(Pos.CENTER_LEFT);
        node.setPadding(new Insets(0, 0, 0, indent));
    }

    Node node() {
        return node;
    }

    void select(Set<CharacterPageDetail> details) {
        boxes.forEach((detail, box) -> box.setSelected(details.contains(detail)));
    }

    Set<CharacterPageDetail> selected() {
        return boxes.entrySet().stream().filter(entry -> entry.getValue().isSelected()).map(Map.Entry::getKey)
                .collect(Collectors.toCollection(() -> EnumSet.noneOf(CharacterPageDetail.class)));
    }

    private static MessageKey messageKey(CharacterPageDetail detail) {
        return switch (detail) {
            case GENDER -> MessageKey.CHARACTERS_FIELD_GENDER;
            case TRAITS -> MessageKey.CHARACTERS_FIELD_TRAITS;
            case BACKGROUND -> MessageKey.CHARACTERS_FIELD_BACKGROUND;
        };
    }
}
