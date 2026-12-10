package at.hsol.fountainizer.ui.editorui.plugin;

import at.hsol.fountainizer.ui.editorui.settings.SettingsFile;
import at.hsol.fountainizer.ui.editorui.window.Extensions;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Properties;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** The management of plugins (plugin spec, 4.3): installing, updating, switching and removing them. */
class PluginHostTest {

    @TempDir
    Path home;
    @TempDir
    Path work;

    private Path settings() {
        return home.resolve("settings.properties");
    }

    private PluginHost host() {
        return new PluginHost(Extensions.withBuiltInParts(), Runnable::run, settings(), home.resolve("plugins"),
                home.resolve("plugin-data"));
    }

    private Path download(TestPlugins.Recipe recipe) throws IOException {
        return TestPlugins.build(recipe, work, work.resolve("downloads").resolve(recipe.id() + "-"
                + recipe.version() + ".jar"));
    }

    private Properties saved() throws IOException {
        return SettingsFile.read(settings());
    }

    @Test
    void anInstalledPluginIsOnWithThePermissionsItAskedFor() throws Exception {
        PluginHost host = host();
        Path jar = download(TestPlugins.Recipe.of("sounds").withPermissions("network,microphone"));

        host.install(host.inspect(jar), jar);

        InstalledPlugin sounds = host.installed().getFirst();
        assertEquals("sounds", sounds.info().orElseThrow().id());
        assertTrue(sounds.on());
        assertEquals(Set.of("network", "microphone"), sounds.granted());
        assertEquals(Optional.of(InstalledPlugin.Change.INSTALLED), sounds.change());
        assertEquals(InstalledPlugin.Status.NEW, sounds.status());
        assertEquals("true", saved().getProperty("plugins.sounds.enabled"));
        assertEquals("microphone,network", saved().getProperty("plugins.sounds.permissions"));
        assertTrue(host.restartNeededProperty().get());
    }

    @Test
    void aJarThatIsNoPluginIsNotInstalled() throws IOException {
        Path jar = download(TestPlugins.Recipe.of("empty").withoutPlugin());

        assertThrows(PluginLoader.NotAPlugin.class, () -> host().inspect(jar));
    }

    @Test
    void anUpdateReplacesTheVersionBefore() throws Exception {
        PluginHost host = host();
        Path first = download(TestPlugins.Recipe.of("sounds"));
        host.install(host.inspect(first), first);
        Path second = download(TestPlugins.Recipe.of("sounds").withVersion("2.0"));

        assertEquals("1.0", host.installedWithId(host.inspect(second)).orElseThrow().info().orElseThrow()
                .version());
        host.install(host.inspect(second), second);

        List<InstalledPlugin> installed = host.installed();
        assertEquals(1, installed.size());
        assertEquals("2.0", installed.getFirst().info().orElseThrow().version());
        assertTrue(Files.exists(home.resolve("plugins/sounds/sounds-2.0.jar")));
    }

    @Test
    void switchingOffAndOnAgainIsNoChange() throws Exception {
        PluginHost host = host();
        Path jar = download(TestPlugins.Recipe.of("sounds"));
        host.install(host.inspect(jar), jar);
        InstalledPlugin sounds = host.installed().getFirst();

        host.switchOn(sounds, false);

        assertFalse(host.installed().getFirst().on());
        assertEquals("false", saved().getProperty("plugins.sounds.enabled"));
        assertEquals(Optional.of(InstalledPlugin.Change.INSTALLED), host.installed().getFirst().change());
    }

    @Test
    void removingKeepsTheDataAndSettingsUnlessAsked() throws Exception {
        PluginHost host = host();
        Path jar = download(TestPlugins.Recipe.of("sounds"));
        host.install(host.inspect(jar), jar);
        SettingsFile.update(settings(), Map.of("plugin.sounds.volume", "7",
                "shortcut.plugin.sounds.play", "Shortcut+P", "plugin.other.volume", "3"));
        Files.createDirectories(home.resolve("plugin-data/sounds"));

        host.remove(host.installed().getFirst(), false);

        assertEquals(List.of(), host.installed());
        assertEquals(null, saved().getProperty("plugins.sounds.enabled"));
        assertEquals("7", saved().getProperty("plugin.sounds.volume"));
        assertTrue(Files.exists(home.resolve("plugin-data/sounds")));

        host.install(host.inspect(jar), jar);
        host.remove(host.installed().getFirst(), true);

        assertEquals(null, saved().getProperty("plugin.sounds.volume"));
        assertEquals(null, saved().getProperty("shortcut.plugin.sounds.play"));
        assertEquals("3", saved().getProperty("plugin.other.volume"));
        assertFalse(Files.exists(home.resolve("plugin-data/sounds")));
    }
}
