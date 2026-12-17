package at.felixb.fountainizer.ui.editorui.details;

import at.felixb.fountainizer.ui.editorui.dock.DockArea;
import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.dock.DockablePane;
import at.felixb.fountainizer.ui.editorui.extension.Register;
import at.felixb.fountainizer.ui.editorui.script.ScriptDocument;
import at.felixb.fountainizer.ui.editorui.window.EditorWindow;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;
import javafx.beans.InvalidationListener;
import javafx.beans.WeakInvalidationListener;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.UnaryOperator;
import java.util.stream.Collectors;

/**
 * The pane "Skript-Details": views of what there is to know about the script (scenes, sections, characters,
 * notes, and those of plugins) to switch between, with a bar of their tabs at the outer edge of the pane. The views
 * come from a register of {@link DetailsView}s; each makes its content for this pane when it is first needed.
 * A click on a tab shows its view; a click on the tab of the view that is shown collapses the docked pane to the
 * bar, a click on a tab opens it again. Which view is shown and whether it is collapsed is part of the
 * {@link DockLayout} of the window.
 */
public final class ScriptDetailsPane {

    private static final String BAR_STYLE_CLASS = "view-tabs";
    private static final double QUARTER_TURN = 90;

    /** The editor's own views; they know of each other (a character in a scene leads to the characters). */
    private final ScenesView scenes = new ScenesView();
    private final SectionsView sections = new SectionsView();
    private final CharactersView characters = new CharactersView();
    private final NotesView notes = new NotesView();
    private final Register<DetailsView> views;
    private final EditorWindow window;
    /** The content each view made for this pane, by the id of the view. */
    private final Map<String, DetailsContent> contents = new HashMap<>();
    /** The script in front; null without one. */
    private ScriptDocument followed;
    private final StackPane content = new StackPane();
    private final DockablePane pane = new DockablePane(DockLayout.DETAILS, "", content, List.of())
            .withTabs(this::bar);
    private DockArea dock;
    /** Held here: the register knows it only weakly, so a closed window can go. */
    private final InvalidationListener viewsChanged = observable -> viewsChanged();

    /**
     * @param views  the views to show, the editor's and those of plugins
     * @param window the window the pane is in
     */
    public ScriptDetailsPane(Register<DetailsView> views, EditorWindow window) {
        this.views = views;
        this.window = window;
        scenes.onCharacter(this::showCharacter);
        views.revisionProperty().addListener(new WeakInvalidationListener(viewsChanged));
    }

    /** The view "Szenen", for its entry in the register. */
    public DetailsContent scenes() {
        return scenes;
    }

    /** The view "Abschnitte", for its entry in the register. */
    public DetailsContent sections() {
        return sections;
    }

    /** The view "Figuren", for its entry in the register. */
    public DetailsContent characters() {
        return characters;
    }

    /** The view "Notizen", for its entry in the register. */
    public DetailsContent notes() {
        return notes;
    }

    /** The window the pane is in, for the views of plugins. */
    public EditorWindow window() {
        return window;
    }

    public DockablePane pane() {
        return pane;
    }

    /** A character clicked in a scene: the view "Figuren" with its entry chosen. */
    private void showCharacter(String key) {
        if (dock != null) {
            dock.change(layout -> layout.showing(DockLayout.DETAILS, DockLayout.CHARACTERS_VIEW));
        }
        characters.select(key);
    }

    /**
     * A click with Strg in the text: on a scene heading the scene in the view "Szenen", on a character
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
        followed = document;
        contents.values().forEach(shown -> shown.follow(document));
    }

    /** The content of {@code view} in this pane; made the first time, and then follows the script in front. */
    private DetailsContent content(DetailsView view) {
        return contents.computeIfAbsent(view.id(), id -> {
            DetailsContent made = view.make().apply(this);
            made.follow(followed);
            return made;
        });
    }

    /** A view came or went: the content of a view that went is dropped, and the tabs are made again. */
    private void viewsChanged() {
        Set<String> registered = views.items().stream().map(DetailsView::id).collect(Collectors.toSet());
        contents.entrySet().removeIf(entry -> {
            boolean gone = !registered.contains(entry.getKey());
            if (gone) {
                entry.getValue().dispose();
            }
            return gone;
        });
        if (dock != null) {
            dock.change(UnaryOperator.identity());
        }
    }

    /** The area the pane is in: a click on a tab changes its layout. */
    public void attach(DockArea area) {
        this.dock = area;
    }

    /** The bar of the tabs for where the pane is; shows the view of the layout. */
    private Node bar(DockLayout.Placement placement) {
        Optional<DetailsView> shown = view(placement.view());
        pane.setTitle(shown.map(DetailsView::name).orElse(""));
        content.getChildren().setAll(shown.map(view -> content(view).node()).stream().toList());
        if (dock != null) { // the order of the characters is kept with the layout of the window
            characters.sorting(dock.layout().characterSort(),
                    sort -> dock.keep(layout -> layout.withCharacterSort(sort)));
        }

        boolean vertical = !placement.floating() && !placement.side().horizontal();
        Pane bar = vertical ? new VBox() : new HBox();
        bar.getStyleClass().addAll(BAR_STYLE_CLASS, vertical ? "vertical" : "horizontal");
        views.items().forEach(view -> {
            ToggleButton tab = new ToggleButton(view.name(), view.icon().get());
            tab.setSelected(!placement.collapsedDocked() && shown.filter(view::equals).isPresent());
            tab.setFocusTraversable(false);
            tab.setTooltip(new Tooltip(view.name()));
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

    private void clicked(DetailsView view) {
        DockLayout.Placement placement = dock.placement(DockLayout.DETAILS);
        boolean showing = !placement.collapsedDocked() && view.id().equals(placement.view());
        if (showing && !placement.floating()) {
            dock.change(layout -> layout.collapsed(DockLayout.DETAILS, true));
        } else {
            dock.change(layout -> layout.showing(DockLayout.DETAILS, view.id()));
        }
    }

    /** The view with that id; the first one for an id that is not (or no longer) known; none without views. */
    private Optional<DetailsView> view(String id) {
        List<DetailsView> all = views.items();
        return all.stream().filter(view -> view.id().equals(id)).findFirst().or(() -> all.stream().findFirst());
    }
}
