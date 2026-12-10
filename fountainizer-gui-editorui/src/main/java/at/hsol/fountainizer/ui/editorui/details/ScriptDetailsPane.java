package at.hsol.fountainizer.ui.editorui.details;

import at.hsol.fountainizer.ui.editorui.common.Icon;
import at.hsol.fountainizer.ui.editorui.common.MessageKey;
import at.hsol.fountainizer.ui.editorui.common.Messages;
import at.hsol.fountainizer.ui.editorui.details.CharactersView;
import at.hsol.fountainizer.ui.editorui.details.NotesView;
import at.hsol.fountainizer.ui.editorui.details.ScenesView;
import at.hsol.fountainizer.ui.editorui.dock.DockArea;
import at.hsol.fountainizer.ui.editorui.dock.DockLayout;
import at.hsol.fountainizer.ui.editorui.dock.DockablePane;
import at.hsol.fountainizer.ui.editorui.script.ScriptDocument;
import at.hsol.fountainizer.ui.editorui.text.ScriptOutline;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.List;
import java.util.Locale;
import java.util.function.Supplier;

/**
 * The pane "Skript-Details" (spec, 4.20): views of what there is to know about the script (scenes, characters,
 * notes, later perhaps statistics …) to switch between, with a bar of their tabs at the outer edge of the pane.
 * A click on a tab shows its view; a click on the tab of the view that is shown collapses the docked pane to the
 * bar, a click on a tab opens it again. Which view is shown and whether it is collapsed is part of the
 * {@link DockLayout} of the window.
 */
public final class ScriptDetailsPane {

    private static final String BAR_STYLE_CLASS = "view-tabs";
    private static final double QUARTER_TURN = 90;

    /**
     * One view.
     *
     * @param id      as in the layout ({@link DockLayout.Placement#view()})
     * @param nameKey its name, on its tab and in the header
     * @param icon    makes its symbol, for its tab
     * @param content what it shows
     */
    private record View(String id, MessageKey nameKey, Supplier<Node> icon, Node content) {
    }

    private final ScenesView scenes = new ScenesView();
    private final CharactersView characters = new CharactersView();
    private final NotesView notes = new NotesView();
    private final List<View> views = List.of(
            new View(DockLayout.SCENES_VIEW, MessageKey.VIEW_SCENES, Icon.SCENES::node, scenes.node()),
            new View(DockLayout.CHARACTERS_VIEW, MessageKey.VIEW_CHARACTERS, Icon.CHARACTERS::node, characters.node()),
            new View(DockLayout.NOTES_VIEW, MessageKey.VIEW_NOTES, Icon.NOTES::node, notes.node()));
    private final StackPane content = new StackPane();
    private final DockablePane pane = new DockablePane(DockLayout.DETAILS, "", content, List.of())
            .withTabs(this::bar);
    private DockArea dock;

    public ScriptDetailsPane() {
        scenes.onCharacter(this::showCharacter);
    }

    public DockablePane pane() {
        return pane;
    }

    /** A character clicked in a scene: the view "Figuren" with its entry chosen (spec, 4.28). */
    private void showCharacter(String key) {
        if (dock != null) {
            dock.change(layout -> layout.showing(DockLayout.DETAILS, DockLayout.CHARACTERS_VIEW));
        }
        characters.select(key);
    }

    /**
     * A click with Strg in the text (spec, 4.37): on a scene heading the scene in the view "Szenen", on a character
     * line the character in the view "Figuren", chosen, opened and scrolled to; elsewhere nothing.
     */
    public void reveal(ScriptDocument document, int line, int column) {
        ScriptOutline outline = document.outlineProperty().get();
        outline.scenes().stream().filter(s -> s.line() == line).findFirst().ifPresentOrElse(scene -> {
            showView(DockLayout.SCENES_VIEW);
            scenes.selectAndOpen(scene.number());
        }, () -> revealSpeaker(document, outline, line, column));
    }

    /** On a character line the character clicked on, in the view "Figuren"; elsewhere nothing. */
    private void revealSpeaker(ScriptDocument document, ScriptOutline outline, int line, int column) {
        List<ScriptOutline.Character> speaking = outline.characters().stream()
                .filter(character -> character.takeLines().contains(line)).toList();
        if (speaking.isEmpty()) {
            return;
        }
        showView(DockLayout.CHARACTERS_VIEW);
        characters.selectAndOpen(speakerAt(speaking, lineText(document, line), column).key());
    }

    /** Of a group ("ROBERT + ALICE") the one clicked on; the first if it cannot be told. */
    static ScriptOutline.Character speakerAt(List<ScriptOutline.Character> speaking, String text, int column) {
        int start = text.lastIndexOf('+', Math.max(0, Math.min(column, text.length()) - 1)) + 1;
        int end = text.indexOf('+', Math.min(column, text.length()));
        String part = text.substring(start, end < 0 ? text.length() : end).toUpperCase(Locale.ROOT);
        return speaking.stream().filter(character -> part.contains(character.name().toUpperCase(Locale.ROOT)))
                .findFirst().orElse(speaking.getFirst());
    }

    private static String lineText(ScriptDocument document, int line) {
        String[] lines = document.editorText().split("\n", -1);
        return line < lines.length ? lines[line] : "";
    }

    private void showView(String view) {
        if (dock != null) {
            dock.change(layout -> layout.showing(DockLayout.DETAILS, view));
        }
    }

    /** The views show what there is to know about {@code document}, the script in front; nothing for null. */
    public void follow(ScriptDocument document) {
        scenes.follow(document);
        characters.follow(document);
        notes.follow(document);
    }

    /** The area the pane is in: a click on a tab changes its layout. */
    public void attach(DockArea area) {
        this.dock = area;
    }

    /** The bar of the tabs for where the pane is; shows the view of the layout. */
    private Node bar(DockLayout.Placement placement) {
        View shown = view(placement.view());
        pane.setTitle(Messages.get(shown.nameKey()));
        content.getChildren().setAll(shown.content());
        if (dock != null) { // the order of the characters is kept with the layout of the window (spec, 4.26)
            characters.sorting(dock.layout().characterSort(),
                    sort -> dock.keep(layout -> layout.withCharacterSort(sort)));
        }

        boolean vertical = !placement.floating() && !placement.side().horizontal();
        Pane bar = vertical ? new VBox() : new HBox();
        bar.getStyleClass().addAll(BAR_STYLE_CLASS, vertical ? "vertical" : "horizontal");
        views.forEach(view -> {
            ToggleButton tab = new ToggleButton(Messages.get(view.nameKey()), view.icon().get());
            tab.setSelected(!placement.collapsedDocked() && view == shown);
            tab.setFocusTraversable(false);
            tab.setTooltip(new Tooltip(Messages.get(view.nameKey())));
            tab.setOnAction(event -> clicked(view));
            if (vertical) {
                // read from the bottom up at the left, from the top down at the right; the symbol stays upright
                double turn = placement.side() == DockLayout.Side.LEFT ? -QUARTER_TURN : QUARTER_TURN;
                tab.setRotate(turn);
                tab.getGraphic().setRotate(-turn);
                bar.getChildren().add(new Group(tab)); // the group takes the room of the turned tab
            } else {
                bar.getChildren().add(tab);
            }
        });
        return bar;
    }

    private void clicked(View view) {
        DockLayout.Placement placement = dock.placement(DockLayout.DETAILS);
        boolean showing = !placement.collapsedDocked() && view.id().equals(placement.view());
        if (showing && !placement.floating()) {
            dock.change(layout -> layout.collapsed(DockLayout.DETAILS, true));
        } else {
            dock.change(layout -> layout.showing(DockLayout.DETAILS, view.id()));
        }
    }

    /** The view with that id; the first one for an id that is not (or no longer) known. */
    private View view(String id) {
        return views.stream().filter(view -> view.id().equals(id)).findFirst().orElse(views.getFirst());
    }
}
