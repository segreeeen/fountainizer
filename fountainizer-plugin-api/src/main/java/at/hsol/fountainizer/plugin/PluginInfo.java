package at.hsol.fountainizer.plugin;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

/**
 * What the editor knows about a plugin, from {@code META-INF/fountainizer-plugin.properties} in its JAR, which the
 * Gradle plugin writes from the {@code fountainizerPlugin} block of the plugin's build (spec 4.1).
 *
 * @param id          unique among all plugins; lower-case letters, digits, dots and hyphens
 * @param api         the version of the plugin API the plugin was built against (spec 5.3)
 * @param permissions what the plugin asks for, such as {@code network} or {@code javafx} (spec 4.4)
 */
public record PluginInfo(String id, String name, String version, String author, String description,
                         Optional<String> website, String api, List<String> permissions) {

    public PluginInfo {
        Objects.requireNonNull(id);
        Objects.requireNonNull(name);
        Objects.requireNonNull(version);
        Objects.requireNonNull(author);
        Objects.requireNonNull(description);
        Objects.requireNonNull(website);
        Objects.requireNonNull(api);
        permissions = List.copyOf(permissions);
    }
}
