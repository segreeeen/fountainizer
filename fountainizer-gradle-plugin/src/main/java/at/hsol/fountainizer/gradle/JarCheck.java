package at.hsol.fountainizer.gradle;

import java.io.IOException;
import java.lang.module.FindException;
import java.lang.module.ModuleDescriptor;
import java.lang.module.ModuleFinder;
import java.lang.module.ModuleReference;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.stream.Collectors;

/**
 * Checks a plugin JAR as the editor will (plugin spec, 4.2, 5.1, 6.3, 6.5), so that a mistake shows when the plugin is
 * built, not only when it is installed: it is a module with exactly one {@code provides … Plugin}, its id is valid,
 * its permissions are known, it has no classes of the API in it, and it requires nothing it may not have.
 */
final class JarCheck {

    static final String PLUGIN_SERVICE = "at.hsol.fountainizer.plugin.Plugin";
    static final Set<String> KNOWN_PERMISSIONS = Set.of("native", "javafx", "web", "network", "microphone",
            "files", "edit");
    /** The modules the editor gives to every plugin. */
    private static final Set<String> FROM_THE_EDITOR = Set.of("fountainizer.plugin.api", "fountainizer.api");
    /** The modules of JavaFX for plugins: only with the permission "javafx". */
    private static final String JAVAFX_PERMISSION = "javafx";
    /** The packages of the API: the editor brings them, a plugin JAR must not. */
    private static final List<String> API_PACKAGES = List.of("at/hsol/fountainizer/plugin/",
            "at/hsol/fountainizer/core/api/");

    private JarCheck() {
    }

    /**
     * What is wrong with the plugin; nothing if it is fine.
     *
     * @param jar         the plugin JAR
     * @param libraries   the libraries it brings along ({@code bundle})
     * @param id          its id
     * @param permissions what it asks for
     */
    static List<String> problems(Path jar, Collection<Path> libraries, String id, Collection<String> permissions)
            throws IOException {
        List<String> problems = new ArrayList<>();
        if (!id.matches("[a-z0-9][a-z0-9.\\-]*")) {
            problems.add("fountainizerPlugin.id '" + id
                    + "' may only have lower-case letters, digits, dots and hyphens");
        }
        Set<String> unknown = permissions.stream().filter(permission -> !KNOWN_PERMISSIONS.contains(permission))
                .collect(Collectors.toCollection(TreeSet::new));
        if (!unknown.isEmpty()) {
            problems.add("fountainizerPlugin.permissions has unknown permissions " + unknown + "; known are "
                    + new TreeSet<>(KNOWN_PERMISSIONS));
        }
        problems.addAll(apiClasses(jar));
        ModuleDescriptor module;
        try {
            List<ModuleReference> modules = new ArrayList<>(ModuleFinder.of(jar).findAll());
            if (modules.size() != 1 || modules.get(0).descriptor().isAutomatic()) {
                problems.add("The JAR is not a Java module: add src/main/java/module-info.java");
                return problems;
            }
            module = modules.get(0).descriptor();
        } catch (FindException e) {
            problems.add("The JAR cannot be read as a module: " + e.getMessage());
            return problems;
        }
        long plugins = module.provides().stream().filter(provides -> provides.service().equals(PLUGIN_SERVICE))
                .mapToLong(provides -> provides.providers().size()).sum();
        if (plugins != 1) {
            problems.add("module-info.java needs exactly one 'provides " + PLUGIN_SERVICE
                    + " with …;', it has " + plugins);
        }
        problems.addAll(requires(module, libraries, Set.copyOf(permissions)));
        return problems;
    }

    /** The classes of the API that were packed into the JAR by mistake. */
    private static List<String> apiClasses(Path jar) throws IOException {
        try (JarFile file = new JarFile(jar.toFile())) {
            List<String> classes = file.stream().map(JarEntry::getName)
                    .filter(name -> name.endsWith(".class"))
                    .filter(name -> API_PACKAGES.stream().anyMatch(name::startsWith))
                    .limit(3).toList();
            return classes.isEmpty() ? List.of() : List.of("The JAR contains classes of the API, such as " + classes
                    + ": the editor brings them, so the API must be compileOnly");
        }
    }

    /** What the plugin may not require (plugin spec, 6.3, 6.5). */
    private static List<String> requires(ModuleDescriptor module, Collection<Path> libraries, Set<String> permissions) {
        Set<String> bundled = libraries.isEmpty() ? Set.of()
                : ModuleFinder.of(libraries.toArray(Path[]::new)).findAll().stream()
                .map(reference -> reference.descriptor().name()).collect(Collectors.toSet());
        List<String> problems = new ArrayList<>();
        for (ModuleDescriptor.Requires requires : module.requires()) {
            String name = requires.name();
            if (bundled.contains(name) || FROM_THE_EDITOR.contains(name) || name.startsWith("java.")
                    || name.startsWith("jdk.")) {
                continue;
            }
            if (name.startsWith("javafx.") || name.equals("fountainizer.plugin.api.fx")) {
                if (!permissions.contains(JAVAFX_PERMISSION)) {
                    problems.add("module-info.java requires " + name + ", but the plugin does not ask for the "
                            + "permission \"javafx\". Build with the toolkit instead, or add the permission "
                            + "(spec 6.5)");
                }
                continue;
            }
            if (name.startsWith("fountainizer.")) {
                problems.add("module-info.java requires " + name + ": plugins must not use the editor's own "
                        + "modules, only fountainizer.plugin.api and fountainizer.api (spec 6.3)");
                continue;
            }
            if (!requires.modifiers().contains(ModuleDescriptor.Requires.Modifier.STATIC)) {
                problems.add("module-info.java requires " + name + ", which the editor does not have: add the "
                        + "library to bundle in the dependencies, so that it comes along in META-INF/lib/");
            }
        }
        return problems;
    }
}
