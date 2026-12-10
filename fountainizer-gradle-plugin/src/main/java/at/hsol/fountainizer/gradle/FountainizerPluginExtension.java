package at.hsol.fountainizer.gradle;

import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;

/**
 * The block {@code fountainizerPlugin { … }} of a plugin's {@code build.gradle}: what the plugin says about itself
 * (plugin spec, 4.1). It is written into the JAR as {@code META-INF/fountainizer-plugin.properties}; the version is
 * the version of the project.
 */
public abstract class FountainizerPluginExtension {

    /** Unique, such as {@code at.example.sounds}: only lower-case letters, digits, dots and hyphens. */
    public abstract Property<String> getId();

    /** The name the editor shows. */
    public abstract Property<String> getName();

    public abstract Property<String> getAuthor();

    public abstract Property<String> getDescription();

    /** Where to find out more; optional. */
    public abstract Property<String> getWebsite();

    /** What the plugin needs (plugin spec, 4.4), such as {@code ['network']}; none by default. */
    public abstract ListProperty<String> getPermissions();
}
