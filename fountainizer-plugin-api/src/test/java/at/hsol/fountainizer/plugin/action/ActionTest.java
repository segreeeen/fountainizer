package at.hsol.fountainizer.plugin.action;

import at.hsol.fountainizer.plugin.internal.MenuPlace;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Building an action (spec 7.1) and where it appears (7.2). */
class ActionTest {

    private static Action.Builder named(String id) {
        return Action.builder(id).setName(id);
    }

    @Test
    void anActionDoesExactlyOneKindOfThing() {
        assertThrows(IllegalStateException.class, () -> named("nothing").build());
        assertThrows(IllegalStateException.class, () -> named("two").onRun(context -> {
        }).onPress(context -> {
        }).build());

        Action held = named("speak").onPress(context -> {
        }).onRelease(context -> {
        }).build();
        Action releasedOnly = named("stop").onRelease(context -> {
        }).build();

        assertTrue(held.isHeld());
        assertTrue(releasedOnly.isHeld());
        assertTrue(releasedOnly.onPress().isEmpty());
        assertFalse(named("run").onRun(context -> {
        }).build().isHeld());
    }

    @Test
    void anActionInNoMenuOfTheMenuBarGoesIntoThePluginsMenu() {
        Action inToolbar = named("insert").onRun(context -> {
        }).showIn(Place.TOOLBAR, Place.EDITOR_CONTEXT_MENU).build();

        assertEquals(List.of(Place.TOOLBAR, Place.EDITOR_CONTEXT_MENU, Place.PLUGINS_MENU), inToolbar.places());
    }

    @Test
    void aMenuOfThePluginInTheMenuBarIsEnough() {
        Place ownMenu = new MenuPlace("plugin.sounds.sounds", true);
        Place inContextMenu = new MenuPlace("plugin.sounds.more", false);

        Action inOwnMenu = named("insert").onRun(context -> {
        }).showIn(ownMenu).build();
        Action inSubmenuOfContextMenu = named("play").onRun(context -> {
        }).showIn(inContextMenu).build();

        assertEquals(List.of(ownMenu), inOwnMenu.places());
        assertEquals(List.of(inContextMenu, Place.PLUGINS_MENU), inSubmenuOfContextMenu.places());
    }
}
