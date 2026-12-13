package at.felixb.fountainizer.ui.editorui.script;

import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;

/** Which plugins a script names in its options after it is saved. */
class PluginNamesTest {

    @Test
    void aRunningPluginIsNamedIfAndOnlyIfTheTextUsesIt() {
        assertEquals(Set.of("at.sounds"), ScriptDocument.pluginsToName(Set.of(), Set.of("at.sounds", "at.radio"),
                Set.of("at.sounds")));
        assertEquals(Set.of(), ScriptDocument.pluginsToName(Set.of("at.sounds"), Set.of("at.sounds"), Set.of()));
    }

    @Test
    void theNameOfAPluginThatIsNotRunningStays() {
        assertEquals(Set.of("at.missing", "at.sounds"), ScriptDocument.pluginsToName(Set.of("at.missing"),
                Set.of("at.sounds"), Set.of("at.sounds")));
    }
}
