package at.felixb.fountainizer.ui.editorui.plugin;

import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.ui.editorui.settings.SettingsFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The settings of a plugin: read from the settings file, saved when the plugin sets them. */
class StoredSettingsTest {

    @TempDir
    Path directory;

    private StoredSettings settings(Properties saved) {
        return new StoredSettings("at.example.wordcount", saved, directory.resolve("settings.properties"),
                Runnable::run, Runnable::run);
    }

    @Test
    void aSettingThatWasNeverSavedHasItsDefault() {
        StoredSettings settings = settings(new Properties());

        assertEquals(true, settings.booleanSetting("visible", true).get());
        assertEquals(12, settings.integerSetting("size", 12).get());
        assertEquals("words", settings.stringSetting("unit", "words").get());
    }

    @Test
    void aSavedSettingIsReadUnderTheIdOfThePlugin() {
        Properties saved = new Properties();
        saved.setProperty("plugin.at.example.wordcount.visible", "false");
        saved.setProperty("plugin.at.example.wordcount.size", "14");
        saved.setProperty("plugin.other.visible", "true");

        StoredSettings settings = settings(saved);

        assertEquals(false, settings.booleanSetting("visible", true).get());
        assertEquals(14, settings.integerSetting("size", 12).get());
    }

    @Test
    void anUnreadableSettingHasItsDefault() {
        Properties saved = new Properties();
        saved.setProperty("plugin.at.example.wordcount.visible", "maybe");
        saved.setProperty("plugin.at.example.wordcount.size", "big");

        StoredSettings settings = settings(saved);

        assertEquals(true, settings.booleanSetting("visible", true).get());
        assertEquals(12, settings.integerSetting("size", 12).get());
    }

    @Test
    void aSettingIsSavedWhenThePluginSetsIt() throws IOException {
        Variable<Boolean> visible = settings(new Properties()).booleanSetting("visible", true);

        visible.set(false);

        Properties file = SettingsFile.read(directory.resolve("settings.properties"));
        assertEquals("false", file.getProperty("plugin.at.example.wordcount.visible"));
    }

    @Test
    void aSettingAskedForAgainIsTheSameVariable() {
        StoredSettings settings = settings(new Properties());

        assertSame(settings.booleanSetting("visible", true), settings.booleanSetting("visible", false));
        assertThrows(IllegalArgumentException.class, () -> settings.stringSetting("visible", "yes"));
        assertThrows(IllegalArgumentException.class, () -> settings.stringSetting("no spaces", "x"));
    }
}
