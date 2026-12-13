package at.felixb.fountainizer.gradle;

import org.gradle.api.Plugin;
import org.gradle.api.Project;
import org.gradle.api.artifacts.Configuration;
import org.gradle.api.file.Directory;
import org.gradle.api.plugins.JavaPlugin;
import org.gradle.api.plugins.JavaPluginExtension;
import org.gradle.api.provider.Provider;
import org.gradle.api.tasks.SourceSetContainer;
import org.gradle.api.tasks.Sync;
import org.gradle.api.tasks.TaskProvider;
import org.gradle.jvm.tasks.Jar;
import org.gradle.jvm.toolchain.JavaLanguageVersion;
import org.gradle.jvm.toolchain.JavaToolchainService;

import java.util.List;
import java.util.Map;

/**
 * The Gradle plugin {@code at.felixb.fountainizer.plugin}. For a plugin project it
 * <ul>
 *     <li>sets Java 25 and adds the plugin API and {@code fountainizer-api} as {@code compileOnly}: the editor brings
 *     them,</li>
 *     <li>writes {@code META-INF/fountainizer-plugin.properties} from the block {@code fountainizerPlugin},</li>
 *     <li>packs the libraries of {@code bundle}, with theirs, into {@code META-INF/lib/},</li>
 *     <li>checks the JAR as the editor will ({@code checkFountainizerPlugin}, part of {@code check}),</li>
 *     <li>starts the editor with the plugin ({@code runFountainizer}, {@link RunFountainizer}), without installing
 *     it: with its own settings in {@code run/}, the permissions the plugin asks for granted; {@code --debug-jvm}
 *     waits for a debugger.</li>
 * </ul>
 */
public class FountainizerPluginPlugin implements Plugin<Project> {

    static final String EXTENSION = "fountainizerPlugin";
    static final String BUNDLE = "bundle";
    private static final String GROUP = "fountainizer";
    private static final String EDITOR = "fountainizerEditor";
    private static final int JAVA = 25;

    @Override
    public void apply(Project project) {
        project.getPluginManager().apply(JavaPlugin.class);
        FountainizerPluginExtension plugin = project.getExtensions().create(EXTENSION,
                FountainizerPluginExtension.class);
        plugin.getPermissions().convention(List.of());
        project.getExtensions().getByType(JavaPluginExtension.class).getToolchain().getLanguageVersion()
                .set(JavaLanguageVersion.of(JAVA));

        Configuration declared = project.getConfigurations().create(BUNDLE, configuration -> {
            configuration.setDescription("Libraries the plugin brings along, packed into META-INF/lib/");
            configuration.setCanBeConsumed(false);
            configuration.setCanBeResolved(false);
        });
        project.getConfigurations().getByName(JavaPlugin.IMPLEMENTATION_CONFIGURATION_NAME).extendsFrom(declared);
        // What is packed: the libraries with theirs, but not what the editor brings anyway. The excludes are on a
        // configuration of their own: on "bundle" they would reach "implementation" and take the API from compiling.
        Configuration bundle = project.getConfigurations().create(BUNDLE + "Packed", configuration -> {
            configuration.setDescription("The libraries packed into META-INF/lib/, with theirs");
            configuration.setCanBeConsumed(false);
            configuration.extendsFrom(declared);
            configuration.exclude(Map.of("group", "at.felixb", "module", "fountainizer-api"));
            configuration.exclude(Map.of("group", "at.felixb", "module", "fountainizer-plugin-api"));
            configuration.exclude(Map.of("group", "at.felixb", "module", "fountainizer-plugin-api-fx"));
            configuration.exclude(Map.of("group", "org.openjfx"));
        });
        String api = "at.felixb:fountainizer-plugin-api:" + Versions.artifacts();
        project.getDependencies().add(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME, api);
        project.getDependencies().add(JavaPlugin.TEST_IMPLEMENTATION_CONFIGURATION_NAME, api);
        // With the permission "javafx", the slots for JavaFX and JavaFX itself, as the editor brings them
        for (String name : List.of(JavaPlugin.COMPILE_ONLY_CONFIGURATION_NAME,
                JavaPlugin.TEST_IMPLEMENTATION_CONFIGURATION_NAME)) {
            project.getConfigurations().getByName(name).withDependencies(dependencies -> {
                if (plugin.getPermissions().get().contains("javafx")) {
                    dependencies.add(project.getDependencies().create(
                            "at.felixb:fountainizer-plugin-api-fx:" + Versions.artifacts()));
                    for (String module : List.of("base", "graphics", "controls")) {
                        dependencies.add(project.getDependencies().create("org.openjfx:javafx-" + module + ":"
                                + Versions.javafx() + ":" + Versions.javafxPlatform()));
                    }
                }
            });
        }

        TaskProvider<WritePluginProperties> properties = writeProperties(project, plugin);
        project.getExtensions().getByType(SourceSetContainer.class).getByName("main").getResources()
                .srcDir(properties);
        TaskProvider<Jar> jar = project.getTasks().named(JavaPlugin.JAR_TASK_NAME, Jar.class);
        jar.configure(task -> task.into("META-INF/lib", spec -> spec.from(bundle)));

        TaskProvider<CheckFountainizerPlugin> check = project.getTasks().register("checkFountainizerPlugin",
                CheckFountainizerPlugin.class, task -> {
                    task.setGroup(GROUP);
                    task.setDescription("Checks the plugin JAR as the editor will");
                    task.getJar().set(jar.flatMap(Jar::getArchiveFile));
                    task.getLibraries().from(bundle);
                    task.getId().set(plugin.getId());
                    task.getPermissions().set(plugin.getPermissions());
                    task.getReport().set(project.getLayout().getBuildDirectory()
                            .file("fountainizer/check.txt"));
                });
        project.getTasks().named("check", task -> task.dependsOn(check));

        registerRun(project, jar, bundle, check);
    }

    private static TaskProvider<WritePluginProperties> writeProperties(Project project,
                                                                      FountainizerPluginExtension plugin) {
        return project.getTasks().register("fountainizerPluginProperties", WritePluginProperties.class, task -> {
            task.setDescription("Writes META-INF/fountainizer-plugin.properties from the block fountainizerPlugin");
            task.getId().set(plugin.getId());
            task.getPluginName().set(plugin.getName());
            task.getVersion().set(project.provider(() -> project.getVersion().toString()));
            task.getAuthor().set(plugin.getAuthor());
            task.getPluginDescription().set(plugin.getDescription());
            task.getWebsite().set(plugin.getWebsite());
            task.getApi().set(Versions.api());
            task.getPermissions().set(plugin.getPermissions());
            task.getOutputDirectory().set(project.getLayout().getBuildDirectory()
                    .dir("generated/fountainizer"));
        });
    }

    /**
     * {@code runFountainizer}: the editor, as published, unpacked into {@code build/fountainizer/editor}; the plugin,
     * laid out as if installed, in {@code build/fountainizer/plugin}.
     */
    private static void registerRun(Project project, TaskProvider<Jar> jar, Configuration bundle,
                                    TaskProvider<CheckFountainizerPlugin> check) {
        Configuration editor = project.getConfigurations().create(EDITOR, configuration -> {
            configuration.setDescription("The Fountainizer editor, for runFountainizer");
            configuration.setCanBeConsumed(false);
            configuration.setTransitive(false);
        });
        project.getDependencies().add(EDITOR, "at.felixb:fountainizer-editor:" + Versions.artifacts() + "@zip");

        Provider<Directory> editorFolder = project.getLayout().getBuildDirectory().dir("fountainizer/editor");
        Provider<Directory> pluginFolder = project.getLayout().getBuildDirectory().dir("fountainizer/plugin");
        TaskProvider<Sync> unpackEditor = project.getTasks().register("unpackFountainizer", Sync.class, task -> {
            task.setDescription("Unpacks the Fountainizer editor for runFountainizer");
            task.from(project.provider(() -> project.zipTree(editor.getSingleFile())));
            task.into(editorFolder);
        });
        TaskProvider<Sync> layOutPlugin = project.getTasks().register("layOutFountainizerPlugin", Sync.class,
                task -> {
                    task.setDescription("Lays the plugin out as the editor installs it, for runFountainizer");
                    task.from(jar);
                    task.into("lib", spec -> spec.from(bundle));
                    task.into(pluginFolder);
                });
        JavaToolchainService toolchains = project.getExtensions().getByType(JavaToolchainService.class);
        project.getTasks().register("runFountainizer", RunFountainizer.class, task -> {
            task.setGroup(GROUP);
            task.setDescription("Starts the Fountainizer editor with this plugin, without installing it; "
                    + "--debug-jvm waits for a debugger");
            task.dependsOn(unpackEditor, layOutPlugin, check);
            task.getLauncher().set(toolchains.launcherFor(spec ->
                    spec.getLanguageVersion().set(JavaLanguageVersion.of(JAVA))));
            task.getEditor().set(editorFolder);
            task.getPlugin().set(pluginFolder);
            task.getHome().set(project.getLayout().getProjectDirectory().dir("run"));
        });
    }
}
