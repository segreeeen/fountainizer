package at.example.sounds;

import at.felixb.fountainizer.plugin.PluginContext;
import at.felixb.fountainizer.plugin.Variable;
import at.felixb.fountainizer.plugin.component.Form;
import at.felixb.fountainizer.plugin.component.TextField;

import java.util.ResourceBundle;
import java.util.function.Consumer;

/**
 * A tab in the editor's settings: the prefixes of the lines, as a form. The fields are tied to settings of the
 * plugin; the editor keeps what is typed until the user presses OK, then stores the settings and tells the plugin.
 */
final class SoundSettings {

    private final PluginContext context;
    private final Variable<String> soundPrefix;
    private final Variable<String> musicPrefix;

    SoundSettings(PluginContext context) {
        this.context = context;
        this.soundPrefix = context.settings().stringSetting("prefix.sound", SoundLines.DEFAULT_SOUND_PREFIX);
        this.musicPrefix = context.settings().stringSetting("prefix.music", SoundLines.DEFAULT_MUSIC_PREFIX);
    }

    /** The lines as the settings say now. */
    SoundLines lines() {
        return new SoundLines(soundPrefix.get(), musicPrefix.get());
    }

    /** Adds the tab, and tells {@code changed} on the plugin's thread when the prefixes change. */
    void start(Consumer<SoundLines> changed) {
        ResourceBundle messages = context.messages();
        context.ui().addSettingsTab(messages.getString("settings.tab"), Form.builder()
                .addHeading(messages.getString("settings.heading"))
                .addExplanation(messages.getString("settings.explanation"))
                .add(messages.getString("settings.sound"),
                        TextField.of(soundPrefix).withPrompt(SoundLines.DEFAULT_SOUND_PREFIX))
                .add(messages.getString("settings.music"),
                        TextField.of(musicPrefix).withPrompt(SoundLines.DEFAULT_MUSIC_PREFIX))
                .build());
        soundPrefix.onChange(prefix -> changed.accept(lines()));
        musicPrefix.onChange(prefix -> changed.accept(lines()));
    }
}
