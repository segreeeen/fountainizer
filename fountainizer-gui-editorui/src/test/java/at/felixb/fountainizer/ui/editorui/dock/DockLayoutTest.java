package at.felixb.fountainizer.ui.editorui.dock;

import at.felixb.fountainizer.ui.editorui.dock.DockLayout;
import at.felixb.fountainizer.ui.editorui.text.ScriptOutline;
import org.junit.jupiter.api.Test;

import java.util.EnumSet;
import java.util.List;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Where the panes of a window are. */
class DockLayoutTest {

    private static final String PREVIEW = DockLayout.PREVIEW;
    private static final Set<DockLayout.Side> ALL = EnumSet.allOf(DockLayout.Side.class);

    @Test
    void byDefaultThePreviewIsRightOfTheEditorHalfTheWidth() {
        DockLayout layout = DockLayout.defaults();
        assertEquals(List.of(PREVIEW), layout.docked(DockLayout.Side.RIGHT));
        assertEquals(List.of(), layout.floating());
        assertEquals(Optional.empty(), layout.size(DockLayout.Side.RIGHT)); // as the window gives it
    }

    @Test
    void byDefaultTheScriptDetailsAreOpenLeftOfTheEditorWithTheScenes() {
        DockLayout layout = DockLayout.defaults();
        assertEquals(List.of(DockLayout.DETAILS), layout.docked(DockLayout.Side.LEFT));
        DockLayout.Placement details = layout.placement(DockLayout.DETAILS);
        assertFalse(details.collapsedDocked());
        assertEquals(DockLayout.SCENES_VIEW, details.view());
        assertEquals(Optional.empty(), layout.size(DockLayout.Side.LEFT));
    }

    @Test
    void showingAViewOpensThePane() {
        DockLayout layout = DockLayout.defaults().collapsed(DockLayout.DETAILS, true)
                .showing(DockLayout.DETAILS, DockLayout.NOTES_VIEW);
        assertFalse(layout.placement(DockLayout.DETAILS).collapsed());
        assertEquals(DockLayout.NOTES_VIEW, layout.placement(DockLayout.DETAILS).view());
        assertTrue(layout.collapsed(DockLayout.DETAILS, true).placement(DockLayout.DETAILS).collapsed());
    }

    @Test
    void aFloatingPaneIsNeverCollapsedToItsBar() {
        DockLayout layout = DockLayout.defaults().collapsed(DockLayout.DETAILS, true)
                .floating(DockLayout.DETAILS, null);
        assertTrue(layout.placement(DockLayout.DETAILS).collapsed()); // kept for when it is docked again
        assertFalse(layout.placement(DockLayout.DETAILS).collapsedDocked());
    }

    @Test
    void dockedAtAnotherSide() {
        DockLayout layout = DockLayout.defaults().dockedAt(PREVIEW, DockLayout.Side.TOP, 0);
        assertEquals(List.of(), layout.docked(DockLayout.Side.RIGHT));
        assertEquals(List.of(PREVIEW), layout.docked(DockLayout.Side.TOP));
    }

    @Test
    void floatingAndDockedBackWhereItWas() {
        DockLayout.Bounds bounds = new DockLayout.Bounds(10, 20, 600, 800);
        DockLayout floating = DockLayout.defaults().dockedAt(PREVIEW, DockLayout.Side.TOP, 0)
                .floating(PREVIEW, bounds);
        assertEquals(List.of(PREVIEW), floating.floating());
        assertEquals(List.of(), floating.docked(DockLayout.Side.TOP));
        DockLayout back = floating.dockedBack(PREVIEW);
        assertEquals(List.of(PREVIEW), back.docked(DockLayout.Side.TOP));
        assertEquals(bounds, back.placement(PREVIEW).bounds()); // floats there again next time
        assertEquals(bounds, back.floating(PREVIEW, null).placement(PREVIEW).bounds());
    }

    @Test
    void hiddenAndShownAgainWhereItWas() {
        DockLayout hidden = DockLayout.defaults().dockedAt(PREVIEW, DockLayout.Side.BOTTOM, 0).shown(PREVIEW, false);
        assertEquals(List.of(), hidden.docked(DockLayout.Side.BOTTOM));
        assertFalse(hidden.placement(PREVIEW).shown());
        DockLayout shown = hidden.shown(PREVIEW, true);
        assertEquals(List.of(PREVIEW), shown.docked(DockLayout.Side.BOTTOM));
        assertTrue(shown.placement(PREVIEW).shown());
    }

    @Test
    void dockingAHiddenPaneShowsIt() {
        DockLayout layout = DockLayout.defaults().shown(PREVIEW, false).dockedAt(PREVIEW, DockLayout.Side.TOP, 0);
        assertEquals(List.of(PREVIEW), layout.docked(DockLayout.Side.TOP));
    }

    @Test
    void sizesStayBetweenATenthAndNineTenths() {
        DockLayout layout = DockLayout.defaults().withSize(DockLayout.Side.LEFT, 0.01)
                .withSize(DockLayout.Side.RIGHT, 1.5);
        assertEquals(0.1, layout.size(DockLayout.Side.LEFT).orElseThrow());
        assertEquals(0.9, layout.size(DockLayout.Side.RIGHT).orElseThrow());
    }

    @Test
    void theNearestSideOfAPoint() {
        assertEquals(DockLayout.Side.LEFT, DockLayout.Side.nearest(0.1, 0.5, ALL).orElseThrow());
        assertEquals(DockLayout.Side.RIGHT, DockLayout.Side.nearest(0.8, 0.4, ALL).orElseThrow());
        assertEquals(DockLayout.Side.TOP, DockLayout.Side.nearest(0.5, 0.05, ALL).orElseThrow());
        assertEquals(DockLayout.Side.BOTTOM, DockLayout.Side.nearest(0.3, 0.9, ALL).orElseThrow());
        // only the allowed sides: the search bar goes to the top or the bottom only
        assertEquals(DockLayout.Side.TOP, DockLayout.Side.nearest(0.05, 0.3,
                EnumSet.of(DockLayout.Side.TOP, DockLayout.Side.BOTTOM)).orElseThrow());
        assertEquals(Optional.empty(), DockLayout.Side.nearest(0.5, 0.5, Set.of()));
    }

    @Test
    void readBackAsWritten() {
        DockLayout layout = DockLayout.defaults().dockedAt(PREVIEW, DockLayout.Side.TOP, 0)
                .floating(PREVIEW, new DockLayout.Bounds(-1920, 0, 640.5, 900))
                .withSize(DockLayout.Side.TOP, 0.35)
                .showing(DockLayout.DETAILS, "scenes").dockedAt(DockLayout.DETAILS, DockLayout.Side.BOTTOM, 0);
        Properties properties = new Properties();
        layout.write(properties, "window.0.");
        assertEquals("top", properties.getProperty("window.0.pane.preview.side"));
        assertEquals(null, properties.getProperty("window.0.side.left")); // never set: not written
        assertEquals(layout, DockLayout.read(properties, "window.0."));
    }

    @Test
    void whatCannotBeReadIsAsByDefault() {
        Properties properties = new Properties();
        properties.setProperty("pane.preview.side", "middle");
        properties.setProperty("pane.preview.bounds", "1,2,three,4");
        properties.setProperty("side.right", "wide");
        assertEquals(DockLayout.defaults(), DockLayout.read(properties, ""));
    }

    @Test
    void theOrderOfTheCharactersIsKeptWithTheSessionByTakesByDefault() {
        assertEquals(ScriptOutline.CharacterSort.TAKES, DockLayout.defaults().characterSort());
        DockLayout byName = DockLayout.defaults().withCharacterSort(ScriptOutline.CharacterSort.NAME)
                .shown(DockLayout.PREVIEW, false);
        assertEquals(ScriptOutline.CharacterSort.NAME, byName.characterSort()); // kept by other changes
        java.util.Properties properties = new java.util.Properties();
        byName.write(properties, "window.0.");
        assertEquals("name", properties.getProperty("window.0.pane.details.characters.sort"));
        assertEquals(ScriptOutline.CharacterSort.NAME, DockLayout.read(properties, "window.0.").characterSort());
    }

    @Test
    void aPaneOfAPluginIsRightOfTheEditorAfterThePreview() {
        DockLayout layout = DockLayout.defaults().knowing(List.of("plugin.sounds.list"));

        assertEquals(List.of(PREVIEW, "plugin.sounds.list"), layout.docked(DockLayout.Side.RIGHT));
    }

    @Test
    void thePlaceOfAPluginPaneIsKeptAlsoWhileThePluginIsMissing() {
        DockLayout layout = DockLayout.defaults().knowing(List.of("plugin.sounds.list"))
                .dockedAt("plugin.sounds.list", DockLayout.Side.BOTTOM, 0);
        Properties properties = new Properties();
        layout.write(properties, "window.0.");

        DockLayout read = DockLayout.read(properties, "window.0.");

        assertEquals(List.of("plugin.sounds.list"), read.docked(DockLayout.Side.BOTTOM));
        assertEquals(layout.placement("plugin.sounds.list"), read.placement("plugin.sounds.list"));
    }

    /** The preview, the script details and the pane "a" stacked at the right, in this order. */
    private static DockLayout threeAtTheRight() {
        return DockLayout.defaults().knowing(List.of("a"))
                .dockedAt(PREVIEW, DockLayout.Side.RIGHT, 0)
                .dockedAt(DockLayout.DETAILS, DockLayout.Side.RIGHT, 1)
                .dockedAt("a", DockLayout.Side.RIGHT, 2);
    }

    @Test
    void aPaneMovesOnePlaceAtItsSide() {
        DockLayout layout = threeAtTheRight();
        assertEquals(List.of(PREVIEW, DockLayout.DETAILS, "a"), layout.docked(DockLayout.Side.RIGHT));

        assertEquals(List.of(PREVIEW, "a", DockLayout.DETAILS), layout.moved(DockLayout.DETAILS, 1, id -> true)
                .orElseThrow().docked(DockLayout.Side.RIGHT));
        assertEquals(List.of(DockLayout.DETAILS, PREVIEW, "a"), layout.moved(DockLayout.DETAILS, -1, id -> true)
                .orElseThrow().docked(DockLayout.Side.RIGHT));
        assertEquals(Optional.empty(), layout.moved(PREVIEW, -1, id -> true), "the first goes no further back");
        assertEquals(Optional.empty(), layout.moved("a", 1, id -> true), "the last goes no further on");
    }

    @Test
    void aPaneMovesPastThePanesThatDoNotCount() {
        DockLayout layout = threeAtTheRight();
        // the script details are not in the window, or drawn otherwise: the move goes past them
        assertEquals(List.of(DockLayout.DETAILS, "a", PREVIEW), layout.moved(PREVIEW, 1,
                id -> !id.equals(DockLayout.DETAILS)).orElseThrow().docked(DockLayout.Side.RIGHT));
        assertEquals(Optional.empty(), layout.moved(PREVIEW, 1, id -> false));
    }

    @Test
    void aPaneAtTheTopMovesSideways() {
        DockLayout layout = DockLayout.defaults().dockedAt(PREVIEW, DockLayout.Side.TOP, 0)
                .dockedAt(DockLayout.DETAILS, DockLayout.Side.TOP, 1);
        assertEquals(List.of(DockLayout.DETAILS, PREVIEW), layout.moved(PREVIEW, 1, id -> true).orElseThrow()
                .docked(DockLayout.Side.TOP));
    }

    @Test
    void aFloatingPaneDoesNotMove() {
        DockLayout layout = threeAtTheRight().floating(DockLayout.DETAILS, null);
        assertEquals(Optional.empty(), layout.moved(DockLayout.DETAILS, 1, id -> true));
    }

    @Test
    void theOrderIsKept() {
        Properties properties = new Properties();
        threeAtTheRight().moved("a", -1, id -> true).orElseThrow().write(properties, "dock.");
        assertEquals(List.of(PREVIEW, "a", DockLayout.DETAILS),
                DockLayout.read(properties, "dock.").knowing(List.of("a")).docked(DockLayout.Side.RIGHT));
    }

    @Test
    void aPaneAtASideItMayNotBeAtGoesToAnAllowedOne() {
        DockLayout layout = DockLayout.defaults().shown(PREVIEW, false)
                .within(PREVIEW, EnumSet.of(DockLayout.Side.BOTTOM, DockLayout.Side.LEFT));
        assertEquals(DockLayout.Side.LEFT, layout.placement(PREVIEW).side(), "the first allowed side");
        assertFalse(layout.placement(PREVIEW).shown(), "still hidden");
        assertEquals(layout, layout.within(PREVIEW, EnumSet.of(DockLayout.Side.LEFT)));
    }
}
