package at.felixb.fountainizer.ui.editorui.window;

import at.felixb.fountainizer.ui.editorui.details.DetailsView;
import at.felixb.fountainizer.ui.editorui.editor.StatusItem;
import at.felixb.fountainizer.ui.editorui.extension.Origin;
import at.felixb.fountainizer.ui.editorui.extension.Registration;
import at.felixb.fountainizer.ui.editorui.settings.EditorAction;
import javafx.beans.property.SimpleBooleanProperty;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExtensionsTest {

    private final Extensions extensions = Extensions.withBuiltInParts();

    @Test
    void theToolbarKeepsItsButtons() {
        assertEquals(List.of("bold", "italic", "underline", "-", "note", "boneyard", "-", "heading", "character",
                "transition", "centered", "lyrics", "-", "pageBreak", "-", "fixSceneNumbers"), names(extensions.toolbar()));
    }

    @Test
    void theButtonsOfAPluginComeAfterALine() {
        WindowAction quit = extensions.action(EditorAction.QUIT.id()).orElseThrow();
        Registration added = extensions.addToToolbar(Origin.plugin("sounds"),
                new ToolbarEntry.ActionButton(quit, "Q", null));

        List<String> names = names(extensions.toolbar());
        assertEquals(List.of("fixSceneNumbers", "-", "quit"), names.subList(names.size() - 3, names.size()));

        added.close();

        assertEquals("fixSceneNumbers", names(extensions.toolbar()).getLast());
    }

    @Test
    void theBarUnderTheEditorHasTheZoom() {
        assertEquals(List.of("zoom"), extensions.statusItems().items().stream().map(StatusItem::id).toList());
    }

    @Test
    void anIdIsTakenOnlyOnce() {
        WindowAction again = WindowAction.running(EditorAction.SAVE, "Speichern", window -> { });

        assertThrows(IllegalArgumentException.class, () -> extensions.addAction(Origin.plugin("sounds"), again));
    }

    @Test
    void anActionThatSwitchesShowsWhatItSwitches() {
        SimpleBooleanProperty shown = new SimpleBooleanProperty();
        WindowAction toolbar = WindowAction.switching(EditorAction.TOOLBAR, "Toolbar", window -> shown);

        shown.set(true);

        assertTrue(toolbar.state(null).orElseThrow().getValue());
    }

    @Test
    void theEditorHasThePreviewAndTheScriptDetailsWithTheirViews() {
        assertEquals(List.of("preview", "details"),
                extensions.panes().items().stream().map(PaneEntry::id).toList());
        assertEquals(List.of("scenes", "sections", "characters", "notes"),
                extensions.detailsViews().items().stream().map(DetailsView::id).toList());
    }

    private static List<String> names(List<ToolbarEntry> entries) {
        return entries.stream().map(entry -> switch (entry) {
            case ToolbarEntry.ActionButton button -> button.action().command().id();
            case ToolbarEntry.Separator separator -> "-";
        }).toList();
    }
}
