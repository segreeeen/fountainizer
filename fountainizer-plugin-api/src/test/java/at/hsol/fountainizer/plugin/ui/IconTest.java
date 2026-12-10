package at.hsol.fountainizer.plugin.ui;

import org.junit.jupiter.api.Test;

import java.util.List;

import static at.hsol.fountainizer.plugin.ui.Icon.accent;
import static at.hsol.fountainizer.plugin.ui.Icon.frame;
import static at.hsol.fountainizer.plugin.ui.Icon.line;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** A symbol of paths in three roles (spec 7.1). */
class IconTest {

    @Test
    void theRolesComeFromTheFactories() {
        Icon icon = Icon.of(frame("M1.5 2.5h13v11h-13z"), accent("M1.5 2.5h5v11h-5z"), line("M4 4L12 12"));

        assertEquals(List.of(Icon.Role.FRAME, Icon.Role.ACCENT, Icon.Role.LINE),
                icon.paths().stream().map(Icon.Path::role).toList());
    }

    @Test
    void onlySvgPathsAreAccepted() {
        assertThrows(IllegalArgumentException.class, () -> frame("<svg onload='x'>"));
        assertThrows(IllegalArgumentException.class, () -> frame("M1 1 url(#a)"));
        assertEquals("m1e-3,2.5 -1 1Z", frame("m1e-3,2.5 -1 1Z").svg());
    }

    @Test
    void aSymbolNeedsAPath() {
        assertThrows(IllegalArgumentException.class, Icon::of);
    }
}
