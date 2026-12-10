package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.plugin.Variable;
import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Path;
import java.util.Properties;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;

/** The settings of a plugin (plugin spec, 8.6): read from the settings file, saved when the plugin sets them. */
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

        assertEquals(true, settings.getBooleanSetting("visible", true).get());
        assertEquals(12, settings.getIntegerSetting("size", 12).get());
        assertEquals("words", settings.getStringSetting("unit", "words").get());
    }

    @Test
    void aSavedSettingIsReadUnderTheIdOfThePlugin() {
        Properties saved = new Properties();
        saved.setProperty("plugin.at.example.wordcount.visible", "false");
        saved.setProperty("plugin.at.example.wordcount.size", "14");
        saved.setProperty("plugin.other.visible", "true");

        StoredSettings settings = settings(saved);

        assertEquals(false, settings.getBooleanSetting("visible", true).get());
        assertEquals(14, settings.getIntegerSetting("size", 12).get());
    }

    @Test
    void anUnreadableSettingHasItsDefault() {
        Properties saved = new Properties();
        saved.setProperty("plugin.at.example.wordcount.visible", "maybe");
        saved.setProperty("plugin.at.example.wordcount.size", "big");

        StoredSettings settings = settings(saved);

        assertEquals(true, settings.getBooleanSetting("visible", true).get());
        assertEquals(12, settings.getIntegerSetting("size", 12).get());
    }

    @Test
    void aSettingIsSavedWhenThePluginSetsIt() throws IOException {
        Variable<Boolean> visible = settings(new Properties()).getBooleanSetting("visible", true);

        visible.set(false);

        Properties file = SettingsFile.read(directory.resolve("settings.properties"));
        assertEquals("false", file.getProperty("plugin.at.example.wordcount.visible"));
    }

    @Test
    void aSettingAskedForAgainIsTheSameVariable() {
        StoredSettings settings = settings(new Properties());

        assertSame(settings.getBooleanSetting("visible", true), settings.getBooleanSetting("visible", false));
        assertThrows(IllegalArgumentException.class, () -> settings.getStringSetting("visible", "yes"));
        assertThrows(IllegalArgumentException.class, () -> settings.getStringSetting("no spaces", "x"));
    }
}
