package at.felixb.fountainizer.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.ConfigurableFileCollection;
import org.gradle.api.file.RegularFileProperty;
import org.gradle.api.provider.ListProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Input;
import org.gradle.api.tasks.InputFile;
import org.gradle.api.tasks.InputFiles;
import org.gradle.api.tasks.OutputFile;
import org.gradle.api.tasks.PathSensitive;
import org.gradle.api.tasks.PathSensitivity;
import org.gradle.api.tasks.TaskAction;

import java.io.File;
import java.io.IOException;
import java.nio.file.Files;
import java.util.List;

/** Checks the plugin JAR as the editor will ({@link JarCheck}); the build fails with what is wrong. */
public abstract class CheckFountainizerPlugin extends DefaultTask {

    @InputFile
    @PathSensitive(PathSensitivity.NONE)
    public abstract RegularFileProperty getJar();

    /** The libraries the plugin brings along. */
    @InputFiles
    @PathSensitive(PathSensitivity.NONE)
    public abstract ConfigurableFileCollection getLibraries();

    @Input
    public abstract Property<String> getId();

    @Input
    public abstract ListProperty<String> getPermissions();

    /** Written when the check passed, so that it runs again only when something changed. */
    @OutputFile
    public abstract RegularFileProperty getReport();

    @TaskAction
    public void check() throws IOException {
        List<String> problems = JarCheck.problems(getJar().get().getAsFile().toPath(),
                getLibraries().getFiles().stream().map(File::toPath).toList(), getId().get(),
                getPermissions().get());
        if (!problems.isEmpty()) {
            throw new GradleException("The plugin cannot be loaded by the editor:\n  - "
                    + String.join("\n  - ", problems));
        }
        File report = getReport().get().getAsFile();
        Files.createDirectories(report.getParentFile().toPath());
        Files.writeString(report.toPath(), "The plugin passed the check.\n");
    }
}
