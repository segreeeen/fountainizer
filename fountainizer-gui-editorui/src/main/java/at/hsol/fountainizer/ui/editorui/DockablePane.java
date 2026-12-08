package at.hsol.fountainizer.ui.editorui;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.RadioMenuItem;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;

import java.util.EnumMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;

/**
 * A pane that can be docked at a side of the editor or float in a window of its own (spec, 4.18), with its header:
 * its title, what the pane adds itself (the preview: HTML or PDF), a list to choose the side it is docked at, a
 * button to let it float or dock it again, and one to hide it; symbols ({@link DockIcons}) with tooltips. The header is also where it is grabbed to drag it
 * ({@link DockArea}).
 */
final class DockablePane {

    private static final String STYLE_CLASS = "dock-pane";

    private final String id;
    private final Label title;
    private final BorderPane node;
    private final HBox header;
    private final MenuButton sideChoice = new MenuButton();
    private final Map<DockLayout.Side, RadioMenuItem> sideItems = new EnumMap<>(DockLayout.Side.class);
    private final Button floatButton = new Button();
    private final Button hideButton = new Button(null, DockIcons.hide());

    /**
     * @param id      as in {@link DockLayout#PANES}
     * @param title   shown in the header and as the title of its own window
     * @param content what the pane shows
     * @param extras  more controls for the header, after the title
     */
    DockablePane(String id, String title, Node content, List<Node> extras) {
        this.id = id;
        this.title = new Label(title);
        this.title.getStyleClass().add("dock-title");

        ToggleGroup sides = new ToggleGroup();
        for (DockLayout.Side side : DockLayout.Side.values()) {
            RadioMenuItem item = new RadioMenuItem(Messages.get(side.messageKey()), DockIcons.side(side));
            item.setToggleGroup(sides);
            sideItems.put(side, item);
            sideChoice.getItems().add(item);
        }
        sideChoice.setFocusTraversable(false);
        floatButton.setFocusTraversable(false);
        hideButton.setFocusTraversable(false);
        hideButton.setTooltip(new Tooltip(Messages.get("dock.hide.tip")));

        Region space = new Region();
        HBox.setHgrow(space, Priority.ALWAYS);
        header = new HBox(this.title);
        header.getChildren().addAll(extras);
        header.getChildren().addAll(space, sideChoice, floatButton, hideButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("dock-header");

        node = new BorderPane(content, header, null, null, null);
        node.getStyleClass().add(STYLE_CLASS);
    }

    String id() {
        return id;
    }

    String title() {
        return title.getText();
    }

    Node node() {
        return node;
    }

    /** Where the pane is grabbed to drag it. */
    Node header() {
        return header;
    }

    /**
     * What the header does: {@code dockAt} with the side chosen in the list, {@code toggleFloating} for the button
     * that lets it float or docks it again, {@code hide} for the one that hides it.
     */
    void onActions(Consumer<DockLayout.Side> dockAt, Runnable toggleFloating, Runnable hide) {
        sideItems.forEach((side, item) -> item.setOnAction(event -> dockAt.accept(side)));
        floatButton.setOnAction(event -> toggleFloating.run());
        hideButton.setOnAction(event -> hide.run());
    }

    /**
     * Shows where the pane is: the list shows the side (or that it floats), the button what it does: let it float,
     * or dock it at the side it goes back to.
     */
    void show(DockLayout.Placement placement) {
        sideItems.forEach((side, item) -> item.setSelected(!placement.floating() && side == placement.side()));
        sideChoice.setGraphic(placement.floating() ? DockIcons.floating() : DockIcons.side(placement.side()));
        sideChoice.setTooltip(new Tooltip(Messages.get("dock.side.tip") + ": " + Messages.get(placement.floating()
                ? "dock.floating" : placement.side().messageKey())));
        floatButton.setGraphic(placement.floating() ? DockIcons.side(placement.side()) : DockIcons.floating());
        floatButton.setTooltip(new Tooltip(Messages.get(placement.floating() ? "dock.dock.tip" : "dock.float.tip")));
    }
}
