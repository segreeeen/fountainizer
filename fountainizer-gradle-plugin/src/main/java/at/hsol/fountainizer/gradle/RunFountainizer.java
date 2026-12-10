package at.hsol.fountainizer.gradle;

import org.gradle.api.DefaultTask;
import org.gradle.api.GradleException;
import org.gradle.api.file.DirectoryProperty;
import org.gradle.api.provider.Property;
import org.gradle.api.tasks.Internal;
import org.gradle.api.tasks.TaskAction;
import org.gradle.api.tasks.options.Option;
import org.gradle.jvm.toolchain.JavaLauncher;
import org.gradle.process.ExecOperations;

import javax.inject.Inject;
import java.io.File;
import java.util.ArrayList;
import java.util.List;

/**
 * Starts the editor with the plugin, without installing it (plugin spec, 4.2): as the editor's own start script does,
 * with all its libraries on the module path, its settings in a folder of their own, and the plugin under
 * development loaded from its folder with the permissions it asks for.
 */
public abstract class RunFountainizer extends DefaultTask {

    static final String EDITOR_MODULE = "fountainizer.gui.editorui/at.hsol.fountainizer.ui.editorui.EditorUi";
    private static final String DEBUG = "-agentlib:jdwp=transport=dt_socket,server=y,suspend=y,address=*:5005";

    private boolean debug;

    /** The Java that runs the editor. */
    @Internal
    public abstract Property<JavaLauncher> getLauncher();

    /** The editor as unpacked: one folder with {@code lib/} in it. */
    @Internal
    public abstract DirectoryProperty getEditor();

    /** The plugin laid out as if installed. */
    @Internal
    public abstract DirectoryProperty getPlugin();

    /** Where the editor keeps its settings, backups and the plugins' data. */
    @Internal
    public abstract DirectoryProperty getHome();

    @Inject
    protected abstract ExecOperations getExecOperations();

    /** {@code --debug-jvm}: the editor waits for a debugger on port 5005 before it starts. */
    @Option(option = "debug-jvm", description = "Waits for a debugger on port 5005 before the editor starts")
    public void setDebug(boolean debug) {
        this.debug = debug;
    }

    @Internal
    public boolean isDebug() {
        return debug;
    }

    @TaskAction
    public void run() {
        File home = getHome().get().getAsFile();
        if (!home.isDirectory() && !home.mkdirs()) {
            throw new GradleException("The folder " + home + " cannot be made");
        }
        List<String> command = new ArrayList<>();
        command.add(getLauncher().get().getExecutablePath().getAsFile().getAbsolutePath());
        if (debug) {
            command.add(DEBUG);
            getLogger().lifecycle("The editor waits for a debugger on port 5005");
        }
        command.add("-Dfountainizer.home=" + home.getAbsolutePath());
        command.add("-Dfountainizer.devPlugin=" + getPlugin().get().getAsFile().getAbsolutePath());
        command.add("--module-path");
        command.add(libraries().getAbsolutePath());
        command.add("--module");
        command.add(EDITOR_MODULE);
        getExecOperations().exec(spec -> {
            spec.commandLine(command);
            spec.setWorkingDir(home);
        });
    }

    /** The {@code lib/} folder of the unpacked editor. */
    private File libraries() {
        File[] folders = getEditor().get().getAsFile().listFiles(folder -> new File(folder, "lib").isDirectory());
        if (folders == null || folders.length != 1) {
            throw new GradleException("The editor in " + getEditor().get().getAsFile() + " has no lib folder");
        }
        return new File(folders[0], "lib");
    }
}
