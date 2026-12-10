package at.hsol.fountainizer.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.Optional;
import org.gradle.api.tasks.OutputDirectory;
import org.gradle.api.tasks.TaskAction;

import java.io.IOException;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Properties;
import java.util.stream.Collectors;

/**
 * Writes {@code META-INF/fountainizer-plugin.properties} (plugin spec, 4.1) from the block
 * {@code fountainizerPlugin}, into a folder that becomes part of the plugin's resources.
 */
public abstract class WritePluginProperties extends DefaultTask {

    @Input
    public abstract Property<String> getId();

    @Input
    public abstract Property<String> getPluginName();

    @Input
    public abstract Property<String> getVersion();

    @Input
    @Optional
    public abstract Property<String> getAuthor();

    @Input
    @Optional
    public abstract Property<String> getPluginDescription();

    @Input
    @Optional
    public abstract Property<String> getWebsite();

    @Input
    public abstract Property<String> getApi();

    @Input
    public abstract ListProperty<String> getPermissions();

    @OutputDirectory
    public abstract DirectoryProperty getOutputDirectory();

    @TaskAction
    public void write() throws IOException {
        Map<String, String> values = new LinkedHashMap<>();
        values.put("id", getId().get());
        values.put("name", getPluginName().get());
        values.put("version", getVersion().get());
        values.put("author", getAuthor().getOrElse(""));
        values.put("description", getPluginDescription().getOrElse(""));
        values.put("website", getWebsite().getOrElse(""));
        values.put("api", getApi().get());
        values.put("permissions", String.join(",", getPermissions().get()));
        Properties properties = new Properties();
        values.forEach((key, value) -> {
            if (!value.isEmpty()) {
                properties.setProperty(key, value);
            }
        });
        Path file = getOutputDirectory().get().getAsFile().toPath().resolve("META-INF/fountainizer-plugin.properties");
        Files.createDirectories(file.getParent());
        StringWriter text = new StringWriter();
        properties.store(text, null);
        // without the line with the date that store writes first: the same plugin gives the same JAR
        String lines = text.toString().lines().filter(line -> !line.startsWith("#")).sorted()
                .collect(Collectors.joining("\n", "", "\n"));
        Files.writeString(file, lines, StandardCharsets.UTF_8);
    }
}
